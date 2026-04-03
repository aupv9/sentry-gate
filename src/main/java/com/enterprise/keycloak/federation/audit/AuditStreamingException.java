package com.enterprise.keycloak.federation.audit;

/**
 * Exception thrown when audit event streaming fails
 */
public class AuditStreamingException extends Exception {
    
    public AuditStreamingException(String message) {
        super(message);
    }
    
    public AuditStreamingException(String message, Throwable cause) {
        super(message, cause);
    }
}
