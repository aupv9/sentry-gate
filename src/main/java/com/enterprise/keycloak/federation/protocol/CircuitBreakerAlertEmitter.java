package com.enterprise.keycloak.federation.protocol;

/**
 * Interface for emitting circuit breaker alerts to monitoring systems.
 * Implementations can send alerts to various destinations:
 * - Logging systems
 * - Metrics systems (Prometheus)
 * - Event streams (Kafka)
 * - Alerting platforms (PagerDuty, Slack)
 */
public interface CircuitBreakerAlertEmitter {
    
    /**
     * Emit a circuit breaker alert.
     *
     * @param alert The alert to emit
     */
    void emitAlert(CircuitBreakerAlert alert);
    
    /**
     * Emit an alert when circuit transitions to OPEN state.
     *
     * @param idpId IdP identifier
     * @param operation Operation that failed
     * @param failureCount Number of failures
     * @param failureRate Failure rate percentage
     */
    default void emitCircuitOpenedAlert(String idpId, String operation, long failureCount, float failureRate) {
        CircuitBreakerAlert alert = CircuitBreakerAlert.builder()
                .idpId(idpId)
                .operation(operation)
                .state("OPEN")
                .timestamp(java.time.Instant.now())
                .message(String.format("Circuit breaker OPENED for IdP %s. Failure count: %d, Failure rate: %.2f%%", 
                        idpId, failureCount, failureRate))
                .severity("ERROR")
                .failureCount(failureCount)
                .failureRate(failureRate)
                .build();
        
        emitAlert(alert);
    }
    
    /**
     * Emit an alert when circuit transitions to HALF_OPEN state.
     *
     * @param idpId IdP identifier
     */
    default void emitCircuitHalfOpenAlert(String idpId) {
        CircuitBreakerAlert alert = CircuitBreakerAlert.builder()
                .idpId(idpId)
                .state("HALF_OPEN")
                .timestamp(java.time.Instant.now())
                .message(String.format("Circuit breaker entered HALF_OPEN state for IdP %s. Testing recovery.", idpId))
                .severity("WARNING")
                .build();
        
        emitAlert(alert);
    }
    
    /**
     * Emit an alert when circuit transitions to CLOSED state (recovery).
     *
     * @param idpId IdP identifier
     */
    default void emitCircuitClosedAlert(String idpId) {
        CircuitBreakerAlert alert = CircuitBreakerAlert.builder()
                .idpId(idpId)
                .state("CLOSED")
                .timestamp(java.time.Instant.now())
                .message(String.format("Circuit breaker CLOSED for IdP %s. Service recovered.", idpId))
                .severity("INFO")
                .build();
        
        emitAlert(alert);
    }
}
