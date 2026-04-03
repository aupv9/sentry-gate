package com.enterprise.keycloak.federation.router;

import org.jboss.logging.Logger;
import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;

/**
 * Factory for creating DefaultFederationRouterProvider instances.
 */
public class DefaultFederationRouterProviderFactory implements FederationRouterProviderFactory {
    
    private static final Logger logger = Logger.getLogger(DefaultFederationRouterProviderFactory.class);
    private static final String PROVIDER_ID = "default";
    
    @Override
    public FederationRouterProvider create(KeycloakSession session) {
        return new DefaultFederationRouterProvider(session);
    }
    
    @Override
    public void init(Config.Scope config) {
        logger.info("Initializing Federation Router Provider");
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        logger.info("Federation Router Provider initialized");
    }
    
    @Override
    public void close() {
        logger.info("Closing Federation Router Provider");
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
