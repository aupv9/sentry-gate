package com.enterprise.keycloak.federation.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Multi-tier cache implementation with cache-aside pattern.
 * 
 * Tier 1: Local cache (Caffeine) - 60s TTL, 1000 entry limit
 * Tier 2: Distributed cache (Redis/Infinispan) - Configurable TTL
 * Tier 3: Database (source of truth)
 * 
 * Read flow: L1 -> L2 -> Database
 * Write flow: Database -> L2 -> L1
 */
public class MultiTierCacheProvider implements CacheProvider {
    
    private static final Logger logger = LoggerFactory.getLogger(MultiTierCacheProvider.class);
    
    private final CacheProvider localCache;
    private final CacheProvider distributedCache;
    private final boolean distributedCacheEnabled;
    
    /**
     * Create multi-tier cache with local and distributed tiers
     */
    public MultiTierCacheProvider(CacheProvider localCache, CacheProvider distributedCache) {
        this.localCache = localCache;
        this.distributedCache = distributedCache;
        this.distributedCacheEnabled = distributedCache != null;
        
        logger.info("MultiTierCacheProvider initialized with distributedCache={}", 
                distributedCacheEnabled ? "enabled" : "disabled");
    }
    
    /**
     * Create multi-tier cache with local tier only
     */
    public MultiTierCacheProvider(CacheProvider localCache) {
        this(localCache, null);
    }
    
    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        // Try L1 cache first
        Optional<T> value = localCache.get(key, type);
        if (value.isPresent()) {
            logger.trace("L1 cache hit for key: {}", key);
            return value;
        }
        
        // Try L2 cache if enabled
        if (distributedCacheEnabled) {
            value = distributedCache.get(key, type);
            if (value.isPresent()) {
                logger.trace("L2 cache hit for key: {}, promoting to L1", key);
                // Promote to L1 cache
                localCache.put(key, value.get());
                return value;
            }
        }
        
        logger.trace("Cache miss for key: {}", key);
        return Optional.empty();
    }
    
    @Override
    public void put(String key, Object value) {
        // Write to both tiers
        localCache.put(key, value);
        
        if (distributedCacheEnabled) {
            distributedCache.put(key, value);
        }
        
        logger.trace("Cached value for key: {} in all tiers", key);
    }
    
    @Override
    public void put(String key, Object value, Duration ttl) {
        // Write to both tiers with custom TTL
        localCache.put(key, value, ttl);
        
        if (distributedCacheEnabled) {
            distributedCache.put(key, value, ttl);
        }
        
        logger.trace("Cached value for key: {} in all tiers with ttl: {}", key, ttl);
    }
    
    @Override
    public void invalidate(String key) {
        // Invalidate in all tiers
        localCache.invalidate(key);
        
        if (distributedCacheEnabled) {
            distributedCache.invalidate(key);
        }
        
        logger.debug("Invalidated key: {} in all tiers", key);
    }
    
    @Override
    public void invalidatePattern(String pattern) {
        // Invalidate pattern in all tiers
        localCache.invalidatePattern(pattern);
        
        if (distributedCacheEnabled) {
            distributedCache.invalidatePattern(pattern);
        }
        
        logger.debug("Invalidated pattern: {} in all tiers", pattern);
    }
    
    @Override
    public <T> CompletableFuture<T> refresh(String key, Class<T> type, Supplier<T> refreshFunction) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                logger.debug("Refreshing cache for key: {}", key);
                
                // Execute refresh function (typically database query)
                T value = refreshFunction.get();
                
                // Update all cache tiers
                put(key, value);
                
                return value;
            } catch (Exception e) {
                logger.error("Error refreshing cache for key: {}", key, e);
                throw new RuntimeException("Cache refresh failed", e);
            }
        });
    }
    
    @Override
    public boolean contains(String key) {
        // Check L1 first
        if (localCache.contains(key)) {
            return true;
        }
        
        // Check L2 if enabled
        if (distributedCacheEnabled) {
            return distributedCache.contains(key);
        }
        
        return false;
    }
    
    @Override
    public CacheStats getStats() {
        // Return L1 stats (most relevant for performance monitoring)
        CacheStats l1Stats = localCache.getStats();
        
        if (distributedCacheEnabled) {
            CacheStats l2Stats = distributedCache.getStats();
            
            // Combine stats from both tiers
            return CacheStats.builder()
                    .hitCount(l1Stats.getHitCount() + l2Stats.getHitCount())
                    .missCount(l1Stats.getMissCount() + l2Stats.getMissCount())
                    .evictionCount(l1Stats.getEvictionCount() + l2Stats.getEvictionCount())
                    .size(l1Stats.getSize())
                    .maxSize(l1Stats.getMaxSize())
                    .build();
        }
        
        return l1Stats;
    }
    
    @Override
    public void clear() {
        localCache.clear();
        
        if (distributedCacheEnabled) {
            distributedCache.clear();
        }
        
        logger.info("Cleared all cache tiers");
    }
    
    @Override
    public void close() {
        localCache.close();
        
        if (distributedCacheEnabled) {
            distributedCache.close();
        }
        
        logger.info("MultiTierCacheProvider closed");
    }
    
    /**
     * Get value with cache-aside pattern.
     * If not in cache, load from source and populate cache.
     * 
     * @param key Cache key
     * @param type Value type
     * @param loader Function to load value from source (e.g., database)
     * @return Value from cache or loaded from source
     */
    public <T> T getOrLoad(String key, Class<T> type, Supplier<T> loader) {
        // Try to get from cache
        Optional<T> cached = get(key, type);
        if (cached.isPresent()) {
            return cached.get();
        }
        
        // Load from source
        logger.debug("Loading value for key: {} from source", key);
        T value = loader.get();
        
        // Populate cache
        if (value != null) {
            put(key, value);
        }
        
        return value;
    }
    
    /**
     * Get value with cache-aside pattern and custom TTL.
     * 
     * @param key Cache key
     * @param type Value type
     * @param loader Function to load value from source
     * @param ttl Time to live
     * @return Value from cache or loaded from source
     */
    public <T> T getOrLoad(String key, Class<T> type, Supplier<T> loader, Duration ttl) {
        // Try to get from cache
        Optional<T> cached = get(key, type);
        if (cached.isPresent()) {
            return cached.get();
        }
        
        // Load from source
        logger.debug("Loading value for key: {} from source with ttl: {}", key, ttl);
        T value = loader.get();
        
        // Populate cache with custom TTL
        if (value != null) {
            put(key, value, ttl);
        }
        
        return value;
    }
}
