package com.enterprise.keycloak.federation.tracing;

import org.keycloak.provider.Provider;

/**
 * Provider interface for distributed tracing
 */
public interface FederationTracingProvider extends Provider {
    
    /**
     * Get the federation tracer instance
     */
    FederationTracer getTracer();
    
    /**
     * Check if tracing is enabled
     */
    boolean isEnabled();
}
