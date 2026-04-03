package com.enterprise.keycloak.federation.resilience;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Metrics for a circuit breaker instance
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CircuitBreakerMetrics {
    
    /**
     * Current state of the circuit breaker
     */
    private String state;
    
    /**
     * Number of failed calls
     */
    private long failureCount;
    
    /**
     * Number of successful calls
     */
    private long successCount;
    
    /**
     * Number of calls not permitted (circuit open)
     */
    private long notPermittedCount;
    
    /**
     * Failure rate percentage (0-100)
     */
    private float failureRate;
    
    /**
     * Timestamp of last failure
     */
    private Instant lastFailureTime;
    
    /**
     * Timestamp of last success
     */
    private Instant lastSuccessTime;
    
    /**
     * Number of buffered calls
     */
    private int bufferedCalls;
    
    /**
     * Number of failed calls in the buffer
     */
    private int failedCalls;
}
