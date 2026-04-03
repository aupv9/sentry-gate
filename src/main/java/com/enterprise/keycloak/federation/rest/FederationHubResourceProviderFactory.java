package com.enterprise.keycloak.federation.rest;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.services.resource.RealmResourceProvider;
import org.keycloak.services.resource.RealmResourceProviderFactory;

/**
 * Factory for FederationHubResourceProvider
 */
public class FederationHubResourceProviderFactory implements RealmResourceProviderFactory {
    
    public static final String ID = "federation-hub";
    
    @Override
    public RealmResourceProvider create(KeycloakSession session) {
        return new FederationHubResourceProvider(session);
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
        return ID;
    }
}
