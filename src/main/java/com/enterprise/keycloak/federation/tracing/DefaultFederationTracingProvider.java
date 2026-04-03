package com.enterprise.keycloak.federation.tracing;

import io.opentelemetry.api.OpenTelemetry;
import org.keycloak.models.KeycloakSession;

/**
 * Default implementation of FederationTracingProvider
 */
public class DefaultFederationTracingProvider implements FederationTracingProvider {
    
    private final FederationTracer tracer;
    private final boolean enabled;
    
    public DefaultFederationTracingProvider(KeycloakSession session, OpenTelemetry openTelemetry, 
                                             boolean enabled) {
        this.enabled = enabled;
        this.tracer = new FederationTracer(openTelemetry, enabled);
    }
    
    @Override
    public FederationTracer getTracer() {
        return tracer;
    }
    
    @Override
    public boolean isEnabled() {
        return enabled;
    }
    
    @Override
    public void close() {
        // Cleanup if needed
    }
}
