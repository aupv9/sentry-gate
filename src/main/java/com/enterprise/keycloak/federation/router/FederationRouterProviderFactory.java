package com.enterprise.keycloak.federation.router;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.ProviderFactory;

/**
 * Factory for creating FederationRouterProvider instances.
 */
public interface FederationRouterProviderFactory extends ProviderFactory<FederationRouterProvider> {
    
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
    
    @Override
    FederationRouterProvider create(KeycloakSession session);
}
