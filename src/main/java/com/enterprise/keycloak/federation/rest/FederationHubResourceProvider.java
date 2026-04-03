package com.enterprise.keycloak.federation.rest;

import org.keycloak.models.KeycloakSession;
import org.keycloak.services.resource.RealmResourceProvider;

/**
 * Provider for Federation Hub REST API resources
 */
public class FederationHubResourceProvider implements RealmResourceProvider {
    
    private final KeycloakSession session;
    
    public FederationHubResourceProvider(KeycloakSession session) {
        this.session = session;
    }
    
    @Override
    public Object getResource() {
        // Return the resource which will handle authentication internally
        return new FederationHubResource(session);
    }
    
    @Override
    public void close() {
        // No resources to close
    }
}
