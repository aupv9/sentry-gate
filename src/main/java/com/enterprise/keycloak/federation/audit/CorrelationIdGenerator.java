package com.enterprise.keycloak.federation.audit;

import java.util.UUID;

/**
 * Utility for generating correlation IDs for distributed tracing
 */
public class CorrelationIdGenerator {
    
    private static final ThreadLocal<String> CORRELATION_ID = new ThreadLocal<>();
    
    /**
     * Generate a new correlation ID
     * 
     * @return A unique correlation ID
     */
    public static String generate() {
        return "trace-" + UUID.randomUUID().toString();
    }
    
    /**
     * Set the correlation ID for the current thread
     * 
     * @param correlationId The correlation ID to set
     */
    public static void set(String correlationId) {
        CORRELATION_ID.set(correlationId);
    }
    
    /**
     * Get the correlation ID for the current thread
     * 
     * @return The current correlation ID, or a new one if not set
     */
    public static String get() {
        String correlationId = CORRELATION_ID.get();
        if (correlationId == null) {
            correlationId = generate();
            CORRELATION_ID.set(correlationId);
        }
        return correlationId;
    }
    
    /**
     * Clear the correlation ID for the current thread
     */
    public static void clear() {
        CORRELATION_ID.remove();
    }
    
    /**
     * Execute a runnable with a specific correlation ID
     * 
     * @param correlationId The correlation ID to use
     * @param runnable The code to execute
     */
    public static void withCorrelationId(String correlationId, Runnable runnable) {
        String previous = CORRELATION_ID.get();
        try {
            set(correlationId);
            runnable.run();
        } finally {
            if (previous != null) {
                set(previous);
            } else {
                clear();
            }
        }
    }
}
