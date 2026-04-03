package com.enterprise.keycloak.federation.cache;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;

/**
 * Factory for creating RedisCacheProvider instances
 */
public class RedisCacheProviderFactory implements CacheProviderFactory {
    
    private static final Logger logger = LoggerFactory.getLogger(RedisCacheProviderFactory.class);
    private static final String PROVIDER_ID = "redis";
    
    private RedisCacheProvider cacheProvider;
    private String host = "localhost";
    private int port = 6379;
    private Duration ttl = Duration.ofSeconds(3600);
    
    @Override
    public CacheProvider create(KeycloakSession session) {
        return cacheProvider;
    }
    
    @Override
    public void init(Config.Scope config) {
        // Read configuration
        host = config.get("host", "localhost");
        port = config.getInt("port", 6379);
        int ttlSeconds = config.getInt("ttl", 3600);
        ttl = Duration.ofSeconds(ttlSeconds);
        
        logger.info("Initializing RedisCacheProviderFactory with host={}, port={}, ttl={}s", 
                host, port, ttlSeconds);
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        try {
            // Create singleton cache provider
            cacheProvider = new RedisCacheProvider(host, port, ttl);
            logger.info("RedisCacheProvider initialized successfully");
        } catch (Exception e) {
            logger.error("Failed to initialize RedisCacheProvider", e);
            throw new RuntimeException("Redis cache initialization failed", e);
        }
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
