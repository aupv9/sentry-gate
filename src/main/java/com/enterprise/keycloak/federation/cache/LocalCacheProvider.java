package com.enterprise.keycloak.federation.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Local in-memory cache implementation using Caffeine.
 * Tier 1 cache with 60s TTL and 1000 entry limit.
 */
public class LocalCacheProvider implements CacheProvider {
    
    private static final Logger logger = LoggerFactory.getLogger(LocalCacheProvider.class);
    
    private static final int DEFAULT_MAX_SIZE = 1000;
    private static final Duration DEFAULT_TTL = Duration.ofSeconds(60);
    
    private final Cache<String, CacheEntry> cache;
    private final Executor asyncExecutor;
    
    public LocalCacheProvider() {
        this(DEFAULT_MAX_SIZE, DEFAULT_TTL);
    }
    
    public LocalCacheProvider(int maxSize, Duration ttl) {
        this.cache = Caffeine.newBuilder()
                .maximumSize(maxSize)
                .expireAfterWrite(ttl)
                .recordStats()
                .build();
        
        this.asyncExecutor = Executors.newFixedThreadPool(4, r -> {
            Thread thread = new Thread(r, "cache-refresh-thread");
            thread.setDaemon(true);
            return thread;
        });
        
        logger.info("LocalCacheProvider initialized with maxSize={}, ttl={}", maxSize, ttl);
    }
    
    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        try {
            CacheEntry entry = cache.getIfPresent(key);
            if (entry == null) {
                logger.trace("Cache miss for key: {}", key);
                return Optional.empty();
            }
            
            if (entry.isExpired()) {
                logger.trace("Cache entry expired for key: {}", key);
                cache.invalidate(key);
                return Optional.empty();
            }
            
            logger.trace("Cache hit for key: {}", key);
            return Optional.of(type.cast(entry.getValue()));
        } catch (Exception e) {
            logger.warn("Error retrieving from cache for key: {}", key, e);
            return Optional.empty();
        }
    }
    
    @Override
    public void put(String key, Object value) {
        put(key, value, DEFAULT_TTL);
    }
    
    @Override
    public void put(String key, Object value, Duration ttl) {
        try {
            CacheEntry entry = new CacheEntry(value, ttl);
            cache.put(key, entry);
            logger.trace("Cached value for key: {} with ttl: {}", key, ttl);
        } catch (Exception e) {
            logger.warn("Error putting to cache for key: {}", key, e);
        }
    }
    
    @Override
    public void invalidate(String key) {
        try {
            cache.invalidate(key);
            logger.debug("Invalidated cache key: {}", key);
        } catch (Exception e) {
            logger.warn("Error invalidating cache key: {}", key, e);
        }
    }
    
    @Override
    public void invalidatePattern(String pattern) {
        try {
            // Convert pattern to regex (simple * wildcard support)
            String regex = pattern.replace("*", ".*");
            
            cache.asMap().keySet().stream()
                    .filter(key -> key.matches(regex))
                    .forEach(cache::invalidate);
            
            logger.debug("Invalidated cache keys matching pattern: {}", pattern);
        } catch (Exception e) {
            logger.warn("Error invalidating cache pattern: {}", pattern, e);
        }
    }
    
    @Override
    public <T> CompletableFuture<T> refresh(String key, Class<T> type, java.util.function.Supplier<T> refreshFunction) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                logger.debug("Refreshing cache for key: {}", key);
                T value = refreshFunction.get();
                put(key, value);
                return value;
            } catch (Exception e) {
                logger.error("Error refreshing cache for key: {}", key, e);
                throw new RuntimeException("Cache refresh failed", e);
            }
        }, asyncExecutor);
    }
    
    @Override
    public boolean contains(String key) {
        CacheEntry entry = cache.getIfPresent(key);
        return entry != null && !entry.isExpired();
    }
    
    @Override
    public com.enterprise.keycloak.federation.cache.CacheStats getStats() {
        CacheStats caffeineStats = cache.stats();
        
        return com.enterprise.keycloak.federation.cache.CacheStats.builder()
                .hitCount(caffeineStats.hitCount())
                .missCount(caffeineStats.missCount())
                .evictionCount(caffeineStats.evictionCount())
                .size(cache.estimatedSize())
                .maxSize(DEFAULT_MAX_SIZE)
                .build();
    }
    
    @Override
    public void clear() {
        cache.invalidateAll();
        logger.info("Cache cleared");
    }
    
    @Override
    public void close() {
        cache.invalidateAll();
        cache.cleanUp();
        logger.info("LocalCacheProvider closed");
    }
    
    /**
     * Internal cache entry with expiration tracking
     */
    private static class CacheEntry {
        private final Object value;
        private final long expiryTime;
        
        public CacheEntry(Object value, Duration ttl) {
            this.value = value;
            this.expiryTime = System.currentTimeMillis() + ttl.toMillis();
        }
        
        public Object getValue() {
            return value;
        }
        
        public boolean isExpired() {
            return System.currentTimeMillis() > expiryTime;
        }
    }
}
