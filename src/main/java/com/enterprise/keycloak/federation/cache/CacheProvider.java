package com.enterprise.keycloak.federation.cache;

import org.keycloak.provider.Provider;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Cache provider interface for multi-tier caching strategy.
 * Supports get, put, invalidate, and refresh operations.
 */
public interface CacheProvider extends Provider {
    
    /**
     * Retrieve value from cache
     * 
     * @param key Cache key
     * @param <T> Value type
     * @return Optional containing cached value if present
     */
    <T> Optional<T> get(String key, Class<T> type);
    
    /**
     * Store value in cache with default TTL
     * 
     * @param key Cache key
     * @param value Value to cache
     */
    void put(String key, Object value);
    
    /**
     * Store value in cache with custom TTL
     * 
     * @param key Cache key
     * @param value Value to cache
     * @param ttl Time to live
     */
    void put(String key, Object value, Duration ttl);
    
    /**
     * Invalidate cache entry
     * 
     * @param key Cache key to invalidate
     */
    void invalidate(String key);
    
    /**
     * Invalidate all cache entries matching pattern
     * 
     * @param pattern Key pattern (e.g., "idp:*")
     */
    void invalidatePattern(String pattern);
    
    /**
     * Refresh cache entry asynchronously
     * 
     * @param key Cache key
     * @param refreshFunction Function to compute new value
     * @param <T> Value type
     * @return CompletableFuture with refreshed value
     */
    <T> CompletableFuture<T> refresh(String key, Class<T> type, java.util.function.Supplier<T> refreshFunction);
    
    /**
     * Check if cache contains key
     * 
     * @param key Cache key
     * @return true if key exists in cache
     */
    boolean contains(String key);
    
    /**
     * Get cache statistics
     * 
     * @return Cache statistics
     */
    CacheStats getStats();
    
    /**
     * Clear all cache entries
     */
    void clear();
}
