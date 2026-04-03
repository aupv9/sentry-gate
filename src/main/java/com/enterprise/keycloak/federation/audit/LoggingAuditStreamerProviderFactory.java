package com.enterprise.keycloak.federation.audit;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;

/**
 * Factory for creating LoggingAuditStreamerProvider instances
 */
public class LoggingAuditStreamerProviderFactory implements AuditStreamerProviderFactory {
    
    private static final String PROVIDER_ID = "logging";
    
    @Override
    public AuditStreamerProvider create(KeycloakSession session) {
        return new LoggingAuditStreamerProvider(session);
    }
    
    @Override
    public void init(Config.Scope config) {
        // No initialization needed
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // No post-initialization needed
    }
    
    @Override
    public void close() {
        // No cleanup needed
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
