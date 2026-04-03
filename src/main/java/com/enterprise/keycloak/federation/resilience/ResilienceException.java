package com.enterprise.keycloak.federation.resilience;

/**
 * Exception thrown when resilience patterns (circuit breaker, retry, timeout) fail
 */
public class ResilienceException extends RuntimeException {
    
    public ResilienceException(String message) {
        super(message);
    }
    
    public ResilienceException(String message, Throwable cause) {
        super(message, cause);
    }
}
