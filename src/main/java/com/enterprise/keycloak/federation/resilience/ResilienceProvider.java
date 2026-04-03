package com.enterprise.keycloak.federation.resilience;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.timelimiter.TimeLimiter;
import org.keycloak.provider.Provider;

import java.util.function.Supplier;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

/**
 * SPI for managing circuit breakers, retries, and timeouts for IdP and enrichment API calls.
 * Provides resilience patterns to protect the system from cascading failures.
 */
public interface ResilienceProvider extends Provider {
    
    /**
     * Get or create a circuit breaker for the specified IdP
     * 
     * @param idpId The IdP identifier
     * @return CircuitBreaker instance
     */
    CircuitBreaker getCircuitBreaker(String idpId);
    
    /**
     * Get or create a circuit breaker for the specified enrichment API
     * 
     * @param enricherId The enrichment API identifier
     * @return CircuitBreaker instance
     */
    CircuitBreaker getEnrichmentCircuitBreaker(String enricherId);
    
    /**
     * Get or create a retry policy for the specified IdP
     * 
     * @param idpId The IdP identifier
     * @return Retry instance
     */
    Retry getRetry(String idpId);
    
    /**
     * Get or create a time limiter for the specified IdP
     * 
     * @param idpId The IdP identifier
     * @return TimeLimiter instance
     */
    TimeLimiter getTimeLimiter(String idpId);
    
    /**
     * Execute a supplier with circuit breaker protection
     * 
     * @param idpId The IdP identifier
     * @param supplier The operation to execute
     * @param <T> Return type
     * @return Result of the operation
     */
    <T> T executeWithCircuitBreaker(String idpId, Supplier<T> supplier);
    
    /**
     * Execute a supplier with circuit breaker and retry protection
     * 
     * @param idpId The IdP identifier
     * @param supplier The operation to execute
     * @param <T> Return type
     * @return Result of the operation
     */
    <T> T executeWithCircuitBreakerAndRetry(String idpId, Supplier<T> supplier);
    
    /**
     * Execute a callable asynchronously with circuit breaker and timeout
     * 
     * @param idpId The IdP identifier
     * @param callable The operation to execute
     * @param <T> Return type
     * @return CompletableFuture with the result
     */
    <T> CompletableFuture<T> executeAsync(String idpId, Callable<T> callable);
    
    /**
     * Execute enrichment API call with circuit breaker protection
     * 
     * @param enricherId The enrichment API identifier
     * @param supplier The operation to execute
     * @param optional Whether the enrichment is optional
     * @param <T> Return type
     * @return Result of the operation, or null if optional and circuit is open
     */
    <T> T executeEnrichment(String enricherId, Supplier<T> supplier, boolean optional);
    
    /**
     * Get the current state of a circuit breaker
     * 
     * @param idpId The IdP identifier
     * @return Circuit breaker state (CLOSED, OPEN, HALF_OPEN)
     */
    String getCircuitBreakerState(String idpId);
    
    /**
     * Get metrics for a circuit breaker
     * 
     * @param idpId The IdP identifier
     * @return Circuit breaker metrics
     */
    CircuitBreakerMetrics getCircuitBreakerMetrics(String idpId);
    
    /**
     * Manually reset a circuit breaker to CLOSED state
     * 
     * @param idpId The IdP identifier
     */
    void resetCircuitBreaker(String idpId);
    
    /**
     * Manually transition a circuit breaker to OPEN state
     * 
     * @param idpId The IdP identifier
     */
    void openCircuitBreaker(String idpId);
}
