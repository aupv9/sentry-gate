package com.enterprise.keycloak.federation.registry;

import org.keycloak.models.KeycloakSession;

/**
 * Factory for DefaultDynamicIdPRegistry
 */
public class DefaultDynamicIdPRegistryFactory implements DynamicIdPRegistryFactory {
    
    private static final String PROVIDER_ID = "default";
    
    @Override
    public DynamicIdPRegistry create(KeycloakSession session) {
        return new DefaultDynamicIdPRegistry(session);
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
