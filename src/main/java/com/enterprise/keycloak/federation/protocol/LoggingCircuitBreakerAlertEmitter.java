package com.enterprise.keycloak.federation.protocol;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Default implementation of CircuitBreakerAlertEmitter that logs alerts.
 * Can be extended to send alerts to external systems.
 */
public class LoggingCircuitBreakerAlertEmitter implements CircuitBreakerAlertEmitter {
    
    private static final Logger logger = LoggerFactory.getLogger(LoggingCircuitBreakerAlertEmitter.class);
    private static final Logger alertLogger = LoggerFactory.getLogger("CIRCUIT_BREAKER_ALERTS");
    
    @Override
    public void emitAlert(CircuitBreakerAlert alert) {
        if (alert == null) {
            return;
        }
        
        // Log to dedicated alert logger for easy filtering
        String logMessage = String.format(
                "[CIRCUIT_BREAKER_ALERT] IdP: %s, State: %s, Operation: %s, Severity: %s, Message: %s",
                alert.getIdpId(),
                alert.getState(),
                alert.getOperation() != null ? alert.getOperation() : "N/A",
                alert.getSeverity(),
                alert.getMessage()
        );
        
        // Log at appropriate level based on severity
        switch (alert.getSeverity().toUpperCase()) {
            case "CRITICAL":
            case "ERROR":
                alertLogger.error(logMessage);
                logger.error("Circuit breaker alert: {}", alert);
                break;
            case "WARNING":
                alertLogger.warn(logMessage);
                logger.warn("Circuit breaker alert: {}", alert);
                break;
            case "INFO":
            default:
                alertLogger.info(logMessage);
                logger.info("Circuit breaker alert: {}", alert);
                break;
        }
        
        // Additional context if available
        if (alert.getFailureCount() != null || alert.getFailureRate() != null) {
            logger.debug("Circuit breaker metrics - Failures: {}, Rate: {}%", 
                    alert.getFailureCount(), alert.getFailureRate());
        }
    }
}
