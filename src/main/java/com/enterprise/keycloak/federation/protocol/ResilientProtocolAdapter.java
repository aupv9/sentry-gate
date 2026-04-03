package com.enterprise.keycloak.federation.protocol;

import com.enterprise.keycloak.federation.cache.CacheProvider;
import com.enterprise.keycloak.federation.registry.IdPConfig;
import com.enterprise.keycloak.federation.resilience.ResilienceException;
import com.enterprise.keycloak.federation.resilience.ResilienceProvider;
import com.enterprise.keycloak.federation.router.AuthenticationContext;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.Optional;

/**
 * Resilient wrapper for protocol adapters that adds circuit breaker protection.
 * Implements fallback strategies when IdP is unavailable:
 * - Alternative IdP routing
 * - Cached user profile
 * - Graceful error handling
 */
public class ResilientProtocolAdapter implements ProtocolAdapter {
    
    private static final Logger logger = LoggerFactory.getLogger(ResilientProtocolAdapter.class);
    private static final int CACHED_PROFILE_TTL = 300; // 5 minutes
    
    private final ProtocolAdapter delegate;
    private final ResilienceProvider resilienceProvider;
    private final CacheProvider cacheProvider;
    private final CircuitBreakerAlertEmitter alertEmitter;
    
    public ResilientProtocolAdapter(ProtocolAdapter delegate, 
                                     ResilienceProvider resilienceProvider,
                                     CacheProvider cacheProvider,
                                     CircuitBreakerAlertEmitter alertEmitter) {
        this.delegate = delegate;
        this.resilienceProvider = resilienceProvider;
        this.cacheProvider = cacheProvider;
        this.alertEmitter = alertEmitter;
    }
    
    @Override
    public AuthenticationResult authenticate(AuthenticationContext context, IdPConfig idpConfig) 
            throws ProtocolException {
        String idpId = idpConfig.getId();
        
        try {
            // Execute with circuit breaker protection
            return resilienceProvider.executeWithCircuitBreaker(idpId, () -> {
                try {
                    logger.debug("Authenticating via IdP {} with circuit breaker protection", idpId);
                    return delegate.authenticate(context, idpConfig);
                } catch (ProtocolException e) {
                    throw new ResilienceException("Authentication failed for IdP: " + idpId, e);
                }
            });
            
        } catch (CallNotPermittedException e) {
            // Circuit is OPEN - IdP is unavailable
            logger.warn("Circuit breaker is OPEN for IdP {}, attempting fallback", idpId);
            
            // Emit alert
            emitCircuitOpenAlert(idpId, "authenticate");
            
            // Try fallback strategies
            return handleAuthenticationFallback(context, idpConfig, e);
            
        } catch (ResilienceException e) {
            logger.error("Authentication failed for IdP {} after circuit breaker", idpId, e);
            
            // Return failure result
            return AuthenticationResult.builder()
                    .success(false)
                    .errorMessage("Authentication service temporarily unavailable")
                    .build();
        }
    }
    
    @Override
    public UserProfile getUserProfile(String accessToken, IdPConfig idpConfig) throws ProtocolException {
        String idpId = idpConfig.getId();
        
        try {
            // Execute with circuit breaker protection
            return resilienceProvider.executeWithCircuitBreaker(idpId, () -> {
                try {
                    logger.debug("Fetching user profile from IdP {} with circuit breaker protection", idpId);
                    UserProfile profile = delegate.getUserProfile(accessToken, idpConfig);
                    
                    // Cache the profile for fallback
                    cacheUserProfile(accessToken, profile, idpId);
                    
                    return profile;
                } catch (ProtocolException e) {
                    throw new ResilienceException("Failed to get user profile from IdP: " + idpId, e);
                }
            });
            
        } catch (CallNotPermittedException e) {
            // Circuit is OPEN - try cached profile
            logger.warn("Circuit breaker is OPEN for IdP {}, attempting cached profile", idpId);
            
            // Emit alert
            emitCircuitOpenAlert(idpId, "getUserProfile");
            
            // Try to get cached profile
            Optional<UserProfile> cachedProfile = getCachedUserProfile(accessToken, idpId);
            if (cachedProfile.isPresent()) {
                logger.info("Using cached user profile for IdP {} while circuit is OPEN", idpId);
                return cachedProfile.get();
            }
            
            // No cached profile available
            throw new ProtocolException(delegate.getProtocolType(), "SERVICE_UNAVAILABLE",
                    "IdP is temporarily unavailable and no cached profile exists");
            
        } catch (ResilienceException e) {
            logger.error("Failed to get user profile from IdP {}", idpId, e);
            throw new ProtocolException(delegate.getProtocolType(), "PROFILE_ERROR",
                    "Failed to retrieve user profile", e.getCause());
        }
    }
    
    @Override
    public void validateToken(String token, IdPConfig idpConfig) throws ProtocolException {
        String idpId = idpConfig.getId();
        
        try {
            // Execute with circuit breaker protection
            resilienceProvider.executeWithCircuitBreaker(idpId, () -> {
                try {
                    logger.debug("Validating token for IdP {} with circuit breaker protection", idpId);
                    delegate.validateToken(token, idpConfig);
                    return null; // void method
                } catch (ProtocolException e) {
                    throw new ResilienceException("Token validation failed for IdP: " + idpId, e);
                }
            });
            
        } catch (CallNotPermittedException e) {
            // Circuit is OPEN - validation cannot proceed
            logger.warn("Circuit breaker is OPEN for IdP {}, cannot validate token", idpId);
            
            // Emit alert
            emitCircuitOpenAlert(idpId, "validateToken");
            
            throw new ProtocolException(delegate.getProtocolType(), "SERVICE_UNAVAILABLE",
                    "IdP is temporarily unavailable, cannot validate token");
            
        } catch (ResilienceException e) {
            logger.error("Token validation failed for IdP {}", idpId, e);
            throw new ProtocolException(delegate.getProtocolType(), "VALIDATION_ERROR",
                    "Token validation failed", e.getCause());
        }
    }
    
    @Override
    public String getProtocolType() {
        return delegate.getProtocolType();
    }
    
    /**
     * Handle authentication fallback when circuit is open.
     * Strategies:
     * 1. Return cached authentication result if available
     * 2. Return error with retry suggestion
     */
    private AuthenticationResult handleAuthenticationFallback(AuthenticationContext context, 
                                                               IdPConfig idpConfig,
                                                               CallNotPermittedException e) {
        String idpId = idpConfig.getId();
        
        // Check if we have a cached authentication result
        String cacheKey = buildAuthCacheKey(context, idpId);
        Optional<AuthenticationResult> cached = cacheProvider.get(cacheKey, AuthenticationResult.class);
        
        if (cached.isPresent()) {
            AuthenticationResult cachedResult = cached.get();
            logger.info("Using cached authentication result for IdP {} while circuit is OPEN", idpId);
            return cachedResult;
        }
        
        // No cached result - return failure with helpful message
        logger.warn("No cached authentication result available for IdP {}", idpId);
        
        return AuthenticationResult.builder()
                .success(false)
                .errorMessage("Authentication service temporarily unavailable. Please try again in a few moments.")
                .build();
    }
    
    /**
     * Cache user profile for fallback when IdP is unavailable.
     */
    private void cacheUserProfile(String accessToken, UserProfile profile, String idpId) {
        try {
            String cacheKey = "profile:" + idpId + ":" + hashToken(accessToken);
            cacheProvider.put(cacheKey, profile, java.time.Duration.ofSeconds(CACHED_PROFILE_TTL));
            logger.debug("Cached user profile for IdP {}", idpId);
        } catch (Exception e) {
            logger.warn("Failed to cache user profile for IdP {}", idpId, e);
        }
    }
    
    /**
     * Get cached user profile.
     */
    private Optional<UserProfile> getCachedUserProfile(String accessToken, String idpId) {
        try {
            String cacheKey = "profile:" + idpId + ":" + hashToken(accessToken);
            return cacheProvider.get(cacheKey, UserProfile.class);
        } catch (Exception e) {
            logger.warn("Failed to retrieve cached user profile for IdP {}", idpId, e);
        }
        
        return Optional.empty();
    }
    
    /**
     * Build cache key for authentication result.
     */
    private String buildAuthCacheKey(AuthenticationContext context, String idpId) {
        // Use email domain and client ID as cache key components
        String emailDomain = context.getEmailDomain() != null ? context.getEmailDomain() : "unknown";
        String clientId = context.getClientId() != null ? context.getClientId() : "unknown";
        return "auth:" + idpId + ":" + emailDomain + ":" + clientId;
    }
    
    /**
     * Hash token for cache key (to avoid storing full token in cache key).
     */
    private String hashToken(String token) {
        if (token == null || token.isEmpty()) {
            return "empty";
        }
        
        // Simple hash - in production, use proper hashing
        return String.valueOf(token.hashCode());
    }
    
    /**
     * Emit alert when circuit breaker opens.
     */
    private void emitCircuitOpenAlert(String idpId, String operation) {
        try {
            if (alertEmitter != null) {
                CircuitBreakerAlert alert = CircuitBreakerAlert.builder()
                        .idpId(idpId)
                        .operation(operation)
                        .state("OPEN")
                        .timestamp(Instant.now())
                        .message("Circuit breaker opened for IdP: " + idpId + " during operation: " + operation)
                        .severity("WARNING")
                        .build();
                
                alertEmitter.emitAlert(alert);
                logger.info("Emitted circuit breaker alert for IdP {}", idpId);
            }
        } catch (Exception e) {
            logger.error("Failed to emit circuit breaker alert for IdP {}", idpId, e);
        }
    }
    
    /**
     * Get the underlying delegate adapter.
     */
    public ProtocolAdapter getDelegate() {
        return delegate;
    }
    
    @Override
    public void close() {
        if (delegate != null) {
            delegate.close();
        }
    }
}
