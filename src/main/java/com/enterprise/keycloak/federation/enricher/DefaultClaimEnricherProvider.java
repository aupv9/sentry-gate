package com.enterprise.keycloak.federation.enricher;

import com.enterprise.keycloak.federation.resilience.ResilienceProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.apache.hc.client5.http.async.methods.SimpleHttpRequest;
import org.apache.hc.client5.http.async.methods.SimpleHttpResponse;
import org.apache.hc.client5.http.async.methods.SimpleRequestBuilder;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.async.CloseableHttpAsyncClient;
import org.apache.hc.client5.http.impl.async.HttpAsyncClients;
import org.apache.hc.core5.concurrent.FutureCallback;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.util.Timeout;
import org.jboss.logging.Logger;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.UserModel;

import java.io.IOException;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

/**
 * Default implementation of ClaimEnricherProvider.
 * Uses Apache HttpClient 5 for async HTTP calls with circuit breaker, retry logic and caching.
 */
public class DefaultClaimEnricherProvider implements ClaimEnricherProvider {

    private static final Logger logger = Logger.getLogger(DefaultClaimEnricherProvider.class);
    private static final ObjectMapper objectMapper = new ObjectMapper();
    private static final int MAX_RETRY_ATTEMPTS = 2;
    private static final long INITIAL_RETRY_DELAY_MS = 100;
    
    // Session-scoped cache for enrichment responses (5 minute TTL)
    private static final Cache<String, Map<String, Object>> enrichmentCache = Caffeine.newBuilder()
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .maximumSize(10000)
            .build();

    private final KeycloakSession session;
    private final CloseableHttpAsyncClient httpClient;
    private final ResilienceProvider resilienceProvider;

    public DefaultClaimEnricherProvider(KeycloakSession session) {
        this.session = session;
        this.resilienceProvider = session.getProvider(ResilienceProvider.class);
        
        // Configure HTTP client with connection pooling
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectionRequestTimeout(Timeout.ofSeconds(5))
                .setResponseTimeout(Timeout.ofSeconds(5))
                .build();

        this.httpClient = HttpAsyncClients.custom()
                .setDefaultRequestConfig(requestConfig)
                .build();
        
        this.httpClient.start();
    }

    @Override
    public CompletableFuture<Map<String, Object>> enrichClaimsAsync(
            UserModel user,
            Map<String, Object> existingClaims,
            List<EnrichmentConfig> enrichers
    ) {
        if (enrichers == null || enrichers.isEmpty()) {
            return CompletableFuture.completedFuture(new HashMap<>(existingClaims));
        }

        // Filter enabled enrichers
        List<EnrichmentConfig> enabledEnrichers = enrichers.stream()
                .filter(EnrichmentConfig::isEnabled)
                .collect(Collectors.toList());

        if (enabledEnrichers.isEmpty()) {
            return CompletableFuture.completedFuture(new HashMap<>(existingClaims));
        }

        // Execute all enrichers in parallel
        List<CompletableFuture<Map<String, Object>>> futures = enabledEnrichers.stream()
                .map(enricher -> callEnrichmentApi(user, existingClaims, enricher)
                        .exceptionally(ex -> {
                            if (enricher.isOptional()) {
                                logger.warnf(ex, "Optional enrichment failed: %s", enricher.getName());
                                return Collections.emptyMap();
                            } else {
                                logger.errorf(ex, "Required enrichment failed: %s", enricher.getName());
                                throw new EnrichmentException(
                                        "Required enrichment failed: " + enricher.getName(),
                                        ex,
                                        false
                                );
                            }
                        }))
                .collect(Collectors.toList());

        // Combine all results
        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .thenApply(v -> {
                    Map<String, Object> result = new HashMap<>(existingClaims);
                    for (CompletableFuture<Map<String, Object>> future : futures) {
                        try {
                            Map<String, Object> enrichmentData = future.get();
                            if (enrichmentData != null) {
                                result.putAll(enrichmentData);
                            }
                        } catch (Exception e) {
                            logger.warnf(e, "Failed to get enrichment result");
                        }
                    }
                    return result;
                });
    }

    @Override
    public Map<String, Object> enrichClaimsSync(
            UserModel user,
            Map<String, Object> existingClaims,
            List<EnrichmentConfig> enrichers,
            Duration timeout
    ) {
        try {
            return enrichClaimsAsync(user, existingClaims, enrichers)
                    .get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            logger.warnf("Enrichment timeout after %d ms", timeout.toMillis());
            
            // Check if any required enrichers
            boolean hasRequired = enrichers.stream()
                    .anyMatch(e2 -> !e2.isOptional() && e2.isEnabled());
            
            if (hasRequired) {
                throw new EnrichmentException("Required enrichment timeout", e, false);
            }
            
            return new HashMap<>(existingClaims);
        } catch (Exception e) {
            logger.errorf(e, "Enrichment failed");
            
            // Check if any required enrichers
            boolean hasRequired = enrichers.stream()
                    .anyMatch(e2 -> !e2.isOptional() && e2.isEnabled());
            
            if (hasRequired) {
                throw new EnrichmentException("Required enrichment failed", e, false);
            }
            
            return new HashMap<>(existingClaims);
        }
    }

    @Override
    public CompletableFuture<Map<String, Object>> callEnrichmentApi(
            UserModel user,
            Map<String, Object> existingClaims,
            EnrichmentConfig enrichmentConfig
    ) {
        // Generate cache key based on user ID and enrichment config
        String cacheKey = generateCacheKey(user.getId(), enrichmentConfig.getId());
        
        // Check cache first - always prefer fresh cached data
        Map<String, Object> cachedResult = enrichmentCache.getIfPresent(cacheKey);
        if (cachedResult != null) {
            logger.debugf("Using cached enrichment data for: %s", enrichmentConfig.getName());
            return CompletableFuture.completedFuture(cachedResult);
        }
        
        // Call API with circuit breaker and retry logic
        // Circuit breaker state check is handled inside callEnrichmentApiWithCircuitBreaker
        return callEnrichmentApiWithCircuitBreaker(user, existingClaims, enrichmentConfig, cacheKey);
    }
    
    /**
     * Call enrichment API with circuit breaker protection.
     * Implements per-API circuit breaker instances with optional enrichment bypass when circuit is open.
     */
    private CompletableFuture<Map<String, Object>> callEnrichmentApiWithCircuitBreaker(
            UserModel user,
            Map<String, Object> existingClaims,
            EnrichmentConfig enrichmentConfig,
            String cacheKey
    ) {
        if (resilienceProvider == null) {
            // No resilience provider, call directly
            logger.debug("No resilience provider available, calling enrichment API directly");
            return callEnrichmentApiWithRetry(user, existingClaims, enrichmentConfig, 0)
                    .thenApply(result -> cacheResult(result, cacheKey))
                    .exceptionally(ex -> handleEnrichmentFailure(ex, enrichmentConfig, cacheKey));
        }
        
        // Check circuit breaker state before attempting call
        String circuitState = resilienceProvider.getCircuitBreakerState(enrichmentConfig.getId());
        logger.debugf("Circuit breaker state for enrichment %s: %s", enrichmentConfig.getName(), circuitState);
        
        // If circuit is open and enrichment is optional, bypass and use cached data
        if ("OPEN".equals(circuitState) && enrichmentConfig.isOptional()) {
            logger.warnf("Circuit breaker is OPEN for optional enrichment %s, bypassing and using cached data",
                    enrichmentConfig.getName());
            
            // Try to use cached data
            Map<String, Object> cachedData = enrichmentCache.getIfPresent(cacheKey);
            if (cachedData != null) {
                logger.debugf("Using cached data for bypassed enrichment: %s", enrichmentConfig.getName());
                return CompletableFuture.completedFuture(cachedData);
            }
            
            // No cached data available, return empty map
            logger.debugf("No cached data available for bypassed enrichment: %s", enrichmentConfig.getName());
            return CompletableFuture.completedFuture(Collections.emptyMap());
        }
        
        // Execute with circuit breaker protection
        try {
            logger.debugf("Executing enrichment %s with circuit breaker protection", enrichmentConfig.getName());
            
            Map<String, Object> result = resilienceProvider.executeEnrichment(
                    enrichmentConfig.getId(),
                    () -> {
                        try {
                            // Execute the API call with retry logic
                            return callEnrichmentApiWithRetry(user, existingClaims, enrichmentConfig, 0)
                                    .get(enrichmentConfig.getTimeoutMs(), TimeUnit.MILLISECONDS);
                        } catch (java.util.concurrent.TimeoutException e) {
                            logger.warnf("Enrichment API call timed out after %d ms: %s",
                                    enrichmentConfig.getTimeoutMs(), enrichmentConfig.getName());
                            throw new EnrichmentException(
                                    "Enrichment timeout: " + enrichmentConfig.getName(),
                                    e,
                                    enrichmentConfig.isOptional()
                            );
                        } catch (Exception e) {
                            logger.warnf(e, "Enrichment API call failed: %s", enrichmentConfig.getName());
                            throw new RuntimeException("Enrichment failed: " + enrichmentConfig.getName(), e);
                        }
                    },
                    enrichmentConfig.isOptional()
            );
            
            // Cache successful result
            if (result != null && !result.isEmpty()) {
                logger.debugf("Enrichment successful, caching result: %s", enrichmentConfig.getName());
                return CompletableFuture.completedFuture(cacheResult(result, cacheKey));
            }
            
            return CompletableFuture.completedFuture(result != null ? result : Collections.emptyMap());
            
        } catch (Exception ex) {
            logger.warnf(ex, "Circuit breaker execution failed for enrichment: %s", enrichmentConfig.getName());
            return CompletableFuture.completedFuture(handleEnrichmentFailure(ex, enrichmentConfig, cacheKey));
        }
    }
    
    /**
     * Cache successful enrichment result.
     */
    private Map<String, Object> cacheResult(Map<String, Object> result, String cacheKey) {
        if (result != null && !result.isEmpty()) {
            enrichmentCache.put(cacheKey, result);
        }
        return result;
    }
    
    /**
     * Handle enrichment failure with fallback to cached data.
     */
    private Map<String, Object> handleEnrichmentFailure(
            Throwable ex,
            EnrichmentConfig enrichmentConfig,
            String cacheKey
    ) {
        // On failure, try to use stale cache if available
        Map<String, Object> staleCache = enrichmentCache.getIfPresent(cacheKey);
        if (staleCache != null && enrichmentConfig.isOptional()) {
            logger.warnf("Using stale cache for failed enrichment: %s", enrichmentConfig.getName());
            return staleCache;
        }
        
        if (enrichmentConfig.isOptional()) {
            logger.warnf(ex, "Optional enrichment failed: %s", enrichmentConfig.getName());
            return Collections.emptyMap();
        }
        
        throw new EnrichmentException(
                "Enrichment failed: " + enrichmentConfig.getName(),
                ex,
                enrichmentConfig.isOptional()
        );
    }

    /**
     * Call enrichment API with retry logic (exponential backoff).
     *
     * @param user              the user model
     * @param existingClaims    existing claims
     * @param enrichmentConfig  enrichment configuration
     * @param attemptNumber     current attempt number (0-based)
     * @return CompletableFuture with enrichment response
     */
    private CompletableFuture<Map<String, Object>> callEnrichmentApiWithRetry(
            UserModel user,
            Map<String, Object> existingClaims,
            EnrichmentConfig enrichmentConfig,
            int attemptNumber
    ) {
        CompletableFuture<Map<String, Object>> future = new CompletableFuture<>();

        try {
            // Build URL with variable substitution
            String url = substituteVariables(enrichmentConfig.getUrl(), user, existingClaims);
            
            logger.debugf("Calling enrichment API (attempt %d/%d): %s - %s", 
                    attemptNumber + 1, MAX_RETRY_ATTEMPTS, enrichmentConfig.getName(), url);

            // Build HTTP request
            SimpleRequestBuilder requestBuilder = SimpleRequestBuilder.create(enrichmentConfig.getMethod())
                    .setUri(url);

            // Add headers
            if (enrichmentConfig.getHeaders() != null) {
                enrichmentConfig.getHeaders().forEach((key, value) -> {
                    String substitutedValue = substituteVariables(value, user, existingClaims);
                    requestBuilder.addHeader(key, substitutedValue);
                });
            }

            SimpleHttpRequest request = requestBuilder.build();

            // Execute async request
            httpClient.execute(request, new FutureCallback<SimpleHttpResponse>() {
                @Override
                public void completed(SimpleHttpResponse response) {
                    try {
                        int statusCode = response.getCode();
                        if (statusCode >= 200 && statusCode < 300) {
                            String body = response.getBodyText();
                            Map<String, Object> responseData = parseResponse(body);
                            Map<String, Object> mappedData = applyMapping(responseData, enrichmentConfig.getMapping());
                            
                            logger.debugf("Enrichment successful: %s", enrichmentConfig.getName());
                            future.complete(mappedData);
                        } else if (shouldRetry(statusCode, attemptNumber)) {
                            // Retry on 5xx errors or 429 (rate limit)
                            logger.warnf("Enrichment API returned status %d, retrying: %s", 
                                    statusCode, enrichmentConfig.getName());
                            retryWithBackoff(user, existingClaims, enrichmentConfig, attemptNumber, future);
                        } else {
                            String error = String.format("Enrichment API returned status %d: %s",
                                    statusCode, enrichmentConfig.getName());
                            logger.warn(error);
                            future.completeExceptionally(new EnrichmentException(error, enrichmentConfig.isOptional()));
                        }
                    } catch (Exception e) {
                        logger.warnf(e, "Failed to parse enrichment response: %s", enrichmentConfig.getName());
                        if (shouldRetry(0, attemptNumber)) {
                            retryWithBackoff(user, existingClaims, enrichmentConfig, attemptNumber, future);
                        } else {
                            future.completeExceptionally(new EnrichmentException(
                                    "Failed to parse enrichment response",
                                    e,
                                    enrichmentConfig.isOptional()
                            ));
                        }
                    }
                }

                @Override
                public void failed(Exception ex) {
                    logger.warnf(ex, "Enrichment API call failed: %s", enrichmentConfig.getName());
                    if (shouldRetry(0, attemptNumber)) {
                        retryWithBackoff(user, existingClaims, enrichmentConfig, attemptNumber, future);
                    } else {
                        future.completeExceptionally(new EnrichmentException(
                                "Enrichment API call failed: " + enrichmentConfig.getName(),
                                ex,
                                enrichmentConfig.isOptional()
                        ));
                    }
                }

                @Override
                public void cancelled() {
                    logger.warnf("Enrichment API call cancelled: %s", enrichmentConfig.getName());
                    future.completeExceptionally(new EnrichmentException(
                            "Enrichment API call cancelled",
                            enrichmentConfig.isOptional()
                    ));
                }
            });

            // Apply timeout
            CompletableFuture.delayedExecutor(enrichmentConfig.getTimeoutMs(), TimeUnit.MILLISECONDS)
                    .execute(() -> {
                        if (!future.isDone()) {
                            if (shouldRetry(0, attemptNumber)) {
                                logger.warnf("Enrichment timeout, retrying: %s", enrichmentConfig.getName());
                                retryWithBackoff(user, existingClaims, enrichmentConfig, attemptNumber, future);
                            } else {
                                future.completeExceptionally(new EnrichmentException(
                                        "Enrichment timeout: " + enrichmentConfig.getName(),
                                        enrichmentConfig.isOptional()
                                ));
                            }
                        }
                    });

        } catch (Exception e) {
            logger.errorf(e, "Failed to initiate enrichment API call: %s", enrichmentConfig.getName());
            future.completeExceptionally(new EnrichmentException(
                    "Failed to initiate enrichment API call",
                    e,
                    enrichmentConfig.isOptional()
            ));
        }

        return future;
    }

    /**
     * Determine if request should be retried based on status code and attempt number.
     *
     * @param statusCode    HTTP status code (0 for non-HTTP errors)
     * @param attemptNumber current attempt number
     * @return true if should retry
     */
    private boolean shouldRetry(int statusCode, int attemptNumber) {
        if (attemptNumber >= MAX_RETRY_ATTEMPTS - 1) {
            return false;
        }
        
        // Retry on 5xx errors, 429 (rate limit), or connection errors (statusCode = 0)
        return statusCode == 0 || statusCode == 429 || (statusCode >= 500 && statusCode < 600);
    }

    /**
     * Retry enrichment call with exponential backoff.
     *
     * @param user              the user model
     * @param existingClaims    existing claims
     * @param enrichmentConfig  enrichment configuration
     * @param attemptNumber     current attempt number
     * @param originalFuture    the original future to complete
     */
    private void retryWithBackoff(
            UserModel user,
            Map<String, Object> existingClaims,
            EnrichmentConfig enrichmentConfig,
            int attemptNumber,
            CompletableFuture<Map<String, Object>> originalFuture
    ) {
        // Calculate exponential backoff delay
        long delayMs = INITIAL_RETRY_DELAY_MS * (long) Math.pow(2, attemptNumber);
        
        logger.debugf("Retrying enrichment after %d ms: %s", delayMs, enrichmentConfig.getName());
        
        CompletableFuture.delayedExecutor(delayMs, TimeUnit.MILLISECONDS)
                .execute(() -> {
                    callEnrichmentApiWithRetry(user, existingClaims, enrichmentConfig, attemptNumber + 1)
                            .whenComplete((result, ex) -> {
                                if (ex != null) {
                                    originalFuture.completeExceptionally(ex);
                                } else {
                                    originalFuture.complete(result);
                                }
                            });
                });
    }

    /**
     * Generate cache key for enrichment result.
     *
     * @param userId           user ID
     * @param enrichmentId     enrichment configuration ID
     * @return cache key
     */
    private String generateCacheKey(String userId, String enrichmentId) {
        return String.format("enrichment:%s:%s", userId, enrichmentId);
    }

    /**
     * Substitute variables in URL or header values.
     * Supports: {userId}, {email}, {username}, and any claim from existingClaims.
     */
    private String substituteVariables(String template, UserModel user, Map<String, Object> existingClaims) {
        if (template == null) {
            return null;
        }

        String result = template;
        
        // User attributes
        result = result.replace("{userId}", user.getId());
        result = result.replace("{username}", user.getUsername() != null ? user.getUsername() : "");
        result = result.replace("{email}", user.getEmail() != null ? user.getEmail() : "");
        result = result.replace("{firstName}", user.getFirstName() != null ? user.getFirstName() : "");
        result = result.replace("{lastName}", user.getLastName() != null ? user.getLastName() : "");

        // Claims
        if (existingClaims != null) {
            for (Map.Entry<String, Object> entry : existingClaims.entrySet()) {
                String placeholder = "{" + entry.getKey() + "}";
                if (result.contains(placeholder) && entry.getValue() != null) {
                    result = result.replace(placeholder, String.valueOf(entry.getValue()));
                }
            }
        }

        return result;
    }

    /**
     * Parse JSON response to map.
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> parseResponse(String body) throws IOException {
        if (body == null || body.trim().isEmpty()) {
            return Collections.emptyMap();
        }

        return objectMapper.readValue(body, Map.class);
    }

    /**
     * Apply mapping configuration to response data.
     * Maps source fields to target claim names.
     */
    private Map<String, Object> applyMapping(Map<String, Object> responseData, Map<String, String> mapping) {
        if (mapping == null || mapping.isEmpty()) {
            return responseData;
        }

        Map<String, Object> result = new HashMap<>();
        
        for (Map.Entry<String, String> entry : mapping.entrySet()) {
            String sourcePath = entry.getKey();
            String targetClaim = entry.getValue();
            
            Object value = extractValueByPath(responseData, sourcePath);
            if (value != null) {
                result.put(targetClaim, value);
            }
        }

        return result;
    }

    /**
     * Extract value from nested map using dot notation or JSONPath.
     */
    private Object extractValueByPath(Map<String, Object> data, String path) {
        if (path == null || data == null) {
            return null;
        }

        // Simple path (no dots)
        if (!path.contains(".") && !path.startsWith("$")) {
            return data.get(path);
        }

        // JSONPath
        if (path.startsWith("$")) {
            try {
                return com.jayway.jsonpath.JsonPath.read(data, path);
            } catch (Exception e) {
                logger.debugf("JSONPath not found: %s", path);
                return null;
            }
        }

        // Dot notation
        String[] parts = path.split("\\.");
        Object current = data;
        
        for (String part : parts) {
            if (current instanceof Map) {
                current = ((Map<?, ?>) current).get(part);
            } else {
                return null;
            }
        }

        return current;
    }

    /**
     * Clear enrichment cache for a specific user.
     *
     * @param userId the user ID
     */
    public static void clearCacheForUser(String userId) {
        enrichmentCache.asMap().keySet().removeIf(key -> key.startsWith("enrichment:" + userId + ":"));
        logger.debugf("Cleared enrichment cache for user: %s", userId);
    }

    /**
     * Clear all enrichment cache entries.
     */
    public static void clearAllCache() {
        enrichmentCache.invalidateAll();
        logger.debug("Cleared all enrichment cache");
    }

    /**
     * Get cache statistics.
     *
     * @return map with cache statistics
     */
    public static Map<String, Object> getCacheStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("size", enrichmentCache.estimatedSize());
        stats.put("hitCount", enrichmentCache.stats().hitCount());
        stats.put("missCount", enrichmentCache.stats().missCount());
        stats.put("hitRate", enrichmentCache.stats().hitRate());
        return stats;
    }
    
    /**
     * Get circuit breaker state for a specific enrichment API.
     *
     * @param enrichmentId the enrichment API identifier
     * @return circuit breaker state (CLOSED, OPEN, HALF_OPEN) or null if no resilience provider
     */
    public String getEnrichmentCircuitBreakerState(String enrichmentId) {
        if (resilienceProvider == null) {
            return null;
        }
        return resilienceProvider.getCircuitBreakerState(enrichmentId);
    }
    
    /**
     * Get circuit breaker metrics for a specific enrichment API.
     *
     * @param enrichmentId the enrichment API identifier
     * @return circuit breaker metrics or null if no resilience provider
     */
    public Map<String, Object> getEnrichmentCircuitBreakerMetrics(String enrichmentId) {
        if (resilienceProvider == null) {
            return null;
        }
        
        try {
            var metrics = resilienceProvider.getCircuitBreakerMetrics(enrichmentId);
            Map<String, Object> result = new HashMap<>();
            result.put("state", metrics.getState());
            result.put("failureCount", metrics.getFailureCount());
            result.put("successCount", metrics.getSuccessCount());
            result.put("notPermittedCount", metrics.getNotPermittedCount());
            result.put("failureRate", metrics.getFailureRate());
            result.put("bufferedCalls", metrics.getBufferedCalls());
            return result;
        } catch (Exception e) {
            logger.warnf(e, "Failed to get circuit breaker metrics for enrichment: %s", enrichmentId);
            return null;
        }
    }
    
    /**
     * Manually reset circuit breaker for a specific enrichment API.
     * Useful for administrative operations.
     *
     * @param enrichmentId the enrichment API identifier
     */
    public void resetEnrichmentCircuitBreaker(String enrichmentId) {
        if (resilienceProvider != null) {
            resilienceProvider.resetCircuitBreaker(enrichmentId);
            logger.infof("Circuit breaker reset for enrichment: %s", enrichmentId);
        }
    }

    @Override
    public void close() {
        try {
            if (httpClient != null) {
                httpClient.close();
            }
        } catch (IOException e) {
            logger.warnf(e, "Failed to close HTTP client");
        }
    }
}
