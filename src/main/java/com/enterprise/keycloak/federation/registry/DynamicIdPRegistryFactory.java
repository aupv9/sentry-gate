package com.enterprise.keycloak.federation.registry;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.ProviderFactory;

/**
 * Factory interface for DynamicIdPRegistry provider
 */
public interface DynamicIdPRegistryFactory extends ProviderFactory<DynamicIdPRegistry> {
    
    @Override
    default void init(Config.Scope config) {
        // Default implementation
    }
    
    @Override
    default void postInit(KeycloakSessionFactory factory) {
        // Default implementation
    }
    
    @Override
    default void close() {
        // Default implementation
    }
}
