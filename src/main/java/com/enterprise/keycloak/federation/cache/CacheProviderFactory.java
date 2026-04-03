package com.enterprise.keycloak.federation.cache;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.ProviderFactory;

/**
 * Factory for creating CacheProvider instances
 */
public interface CacheProviderFactory extends ProviderFactory<CacheProvider> {
    
    @Override
    CacheProvider create(KeycloakSession session);
    
    @Override
    void init(Config.Scope config);
    
    @Override
    void postInit(KeycloakSessionFactory factory);
    
    @Override
    void close();
    
    @Override
    String getId();
}
