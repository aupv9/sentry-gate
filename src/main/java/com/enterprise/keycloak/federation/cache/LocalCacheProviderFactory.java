package com.enterprise.keycloak.federation.cache;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;

/**
 * Factory for creating LocalCacheProvider instances
 */
public class LocalCacheProviderFactory implements CacheProviderFactory {
    
    private static final Logger logger = LoggerFactory.getLogger(LocalCacheProviderFactory.class);
    private static final String PROVIDER_ID = "local";
    
    private LocalCacheProvider cacheProvider;
    private int maxSize = 1000;
    private Duration ttl = Duration.ofSeconds(60);
    
    @Override
    public CacheProvider create(KeycloakSession session) {
        return cacheProvider;
    }
    
    @Override
    public void init(Config.Scope config) {
        // Read configuration
        maxSize = config.getInt("maxSize", 1000);
        int ttlSeconds = config.getInt("ttl", 60);
        ttl = Duration.ofSeconds(ttlSeconds);
        
        logger.info("Initializing LocalCacheProviderFactory with maxSize={}, ttl={}s", maxSize, ttlSeconds);
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // Create singleton cache provider
        cacheProvider = new LocalCacheProvider(maxSize, ttl);
        logger.info("LocalCacheProvider initialized");
    }
    
    @Override
    public void close() {
        if (cacheProvider != null) {
            cacheProvider.close();
        }
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
