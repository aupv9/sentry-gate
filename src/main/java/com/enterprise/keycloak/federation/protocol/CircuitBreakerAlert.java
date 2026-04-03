package com.enterprise.keycloak.federation.protocol;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Alert emitted when circuit breaker state changes.
 * Used for monitoring and alerting systems.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CircuitBreakerAlert {
    
    /**
     * IdP identifier
     */
    private String idpId;
    
    /**
     * Operation that triggered the alert (authenticate, getUserProfile, validateToken)
     */
    private String operation;
    
    /**
     * Circuit breaker state (OPEN, HALF_OPEN, CLOSED)
     */
    private String state;
    
    /**
     * Timestamp when alert was generated
     */
    private Instant timestamp;
    
    /**
     * Alert message
     */
    private String message;
    
    /**
     * Alert severity (INFO, WARNING, ERROR, CRITICAL)
     */
    private String severity;
    
    /**
     * Additional context information
     */
    private String context;
    
    /**
     * Failure count that triggered the alert
     */
    private Long failureCount;
    
    /**
     * Failure rate percentage
     */
    private Float failureRate;
}
