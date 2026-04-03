package com.enterprise.keycloak.federation.cache;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;

/**
 * Factory for creating MultiTierCacheProvider instances.
 * Configures L1 (local) and L2 (distributed) cache tiers.
 */
public class MultiTierCacheProviderFactory implements CacheProviderFactory {
    
    private static final Logger logger = LoggerFactory.getLogger(MultiTierCacheProviderFactory.class);
    private static final String PROVIDER_ID = "multi-tier";
    
    private MultiTierCacheProvider cacheProvider;
    
    // L1 configuration
    private int l1MaxSize = 1000;
    private Duration l1Ttl = Duration.ofSeconds(60);
    
    // L2 configuration
    private String l2Type = "redis"; // redis, infinispan, or none
    private String l2Host = "localhost";
    private int l2Port = 6379;
    private Duration l2Ttl = Duration.ofSeconds(3600);
    
    @Override
    public CacheProvider create(KeycloakSession session) {
        return cacheProvider;
    }
    
    @Override
    public void init(Config.Scope config) {
        // L1 configuration
        l1MaxSize = config.getInt("l1.maxSize", 1000);
        l1Ttl = Duration.ofSeconds(config.getInt("l1.ttl", 60));
        
        // L2 configuration
        l2Type = config.get("l2.type", "redis");
        l2Host = config.get("l2.host", "localhost");
        l2Port = config.getInt("l2.port", 6379);
        l2Ttl = Duration.ofSeconds(config.getInt("l2.ttl", 3600));
        
        logger.info("Initializing MultiTierCacheProviderFactory with l1(maxSize={}, ttl={}s), l2(type={}, host={}, port={}, ttl={}s)",
                l1MaxSize, l1Ttl.getSeconds(), l2Type, l2Host, l2Port, l2Ttl.getSeconds());
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        try {
            // Create L1 cache (local)
            CacheProvider localCache = new LocalCacheProvider(l1MaxSize, l1Ttl);
            logger.info("L1 cache (local) initialized");
            
            // Create L2 cache (distributed) if enabled
            CacheProvider distributedCache = null;
            if (!"none".equalsIgnoreCase(l2Type)) {
                distributedCache = createDistributedCache(factory);
                logger.info("L2 cache ({}) initialized", l2Type);
            } else {
                logger.info("L2 cache disabled");
            }
            
            // Create multi-tier cache
            cacheProvider = new MultiTierCacheProvider(localCache, distributedCache);
            logger.info("MultiTierCacheProvider initialized successfully");
            
        } catch (Exception e) {
            logger.error("Failed to initialize MultiTierCacheProvider", e);
            throw new RuntimeException("Multi-tier cache initialization failed", e);
        }
    }
    
    /**
     * Create distributed cache based on configuration
     */
    private CacheProvider createDistributedCache(KeycloakSessionFactory factory) {
        switch (l2Type.toLowerCase()) {
            case "redis":
                return new RedisCacheProvider(l2Host, l2Port, l2Ttl);
                
            case "infinispan":
                // Infinispan support disabled - dependencies not available
                logger.warn("Infinispan cache requested but not available, using local cache only");
                return null;
                // TODO: Re-enable when Infinispan dependencies are added
                // KeycloakSession session = factory.create();
                // try {
                //     var infinispanProvider = session.getProvider(
                //             org.keycloak.connections.infinispan.InfinispanConnectionProvider.class);
                //     var cacheManager = infinispanProvider.getCache("realms");
                //     return new InfinispanCacheProvider(cacheManager, l2Ttl);
                // } finally {
                //     session.close();
                // }
                
            default:
                logger.warn("Unknown L2 cache type: {}, using local cache only", l2Type);
                return null;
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
