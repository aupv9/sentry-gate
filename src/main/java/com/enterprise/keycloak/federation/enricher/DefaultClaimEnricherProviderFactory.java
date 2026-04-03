package com.enterprise.keycloak.federation.enricher;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;

/**
 * Factory for creating DefaultClaimEnricherProvider instances.
 */
public class DefaultClaimEnricherProviderFactory implements ClaimEnricherProviderFactory {

    private static final String PROVIDER_ID = "default";

    @Override
    public ClaimEnricherProvider create(KeycloakSession session) {
        return new DefaultClaimEnricherProvider(session);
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
