package com.enterprise.keycloak.federation.resilience;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.ProviderFactory;

/**
 * Factory for creating ResilienceProvider instances
 */
public class ResilienceProviderFactory implements ProviderFactory<ResilienceProvider> {
    
    private static final String PROVIDER_ID = "default";
    
    @Override
    public ResilienceProvider create(KeycloakSession session) {
        return new DefaultResilienceProvider(session);
    }
    
    @Override
    public void init(Config.Scope config) {
        // Initialize with configuration if needed
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // Post-initialization if needed
    }
    
    @Override
    public void close() {
        // Cleanup if needed
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
