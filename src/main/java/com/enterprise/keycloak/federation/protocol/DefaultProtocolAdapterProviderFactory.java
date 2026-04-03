package com.enterprise.keycloak.federation.protocol;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;

/**
 * Factory for creating DefaultProtocolAdapterProvider instances.
 */
public class DefaultProtocolAdapterProviderFactory implements ProtocolAdapterProviderFactory {
    
    private static final String PROVIDER_ID = "default";
    
    @Override
    public ProtocolAdapterProvider create(KeycloakSession session) {
        return new DefaultProtocolAdapterProvider(session);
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
        // No resources to close
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
