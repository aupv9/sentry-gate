package com.enterprise.keycloak.federation.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Resilient cache provider with graceful degradation.
 * Falls back to no-op behavior when cache is unavailable.
 */
public class ResilientCacheProvider implements CacheProvider {
    
    private static final Logger logger = LoggerFactory.getLogger(ResilientCacheProvider.class);
    
    private final CacheProvider delegate;
    private volatile boolean cacheAvailable = true;
    private volatile long lastFailureTime = 0;
    private static final long CIRCUIT_BREAKER_TIMEOUT = 30000; // 30 seconds
    
    public ResilientCacheProvider(CacheProvider delegate) {
        this.delegate = delegate;
        logger.info("ResilientCacheProvider initialized");
    }
    
    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        if (!isCacheAvailable()) {
            logger.trace("Cache unavailable, returning empty for key: {}", key);
            return Optional.empty();
        }
        
        try {
            Optional<T> result = delegate.get(key, type);
            markSuccess();
            return result;
        } catch (Exception e) {
            markFailure(e);
            return Optional.empty();
        }
    }
    
    @Override
    public void put(String key, Object value) {
        if (!isCacheAvailable()) {
            logger.trace("Cache unavailable, skipping put for key: {}", key);
            return;
        }
        
        try {
            delegate.put(key, value);
            markSuccess();
        } catch (Exception e) {
            markFailure(e);
        }
    }
    
    @Override
    public void put(String key, Object value, Duration ttl) {
        if (!isCacheAvailable()) {
            logger.trace("Cache unavailable, skipping put for key: {}", key);
            return;
        }
        
        try {
            delegate.put(key, value, ttl);
            markSuccess();
        } catch (Exception e) {
            markFailure(e);
        }
    }
    
    @Override
    public void invalidate(String key) {
        if (!isCacheAvailable()) {
            logger.trace("Cache unavailable, skipping invalidate for key: {}", key);
            return;
        }
        
        try {
            delegate.invalidate(key);
            markSuccess();
        } catch (Exception e) {
            markFailure(e);
        }
    }
    
    @Override
    public void invalidatePattern(String pattern) {
        if (!isCacheAvailable()) {
            logger.trace("Cache unavailable, skipping invalidate pattern: {}", pattern);
            return;
        }
        
        try {
            delegate.invalidatePattern(pattern);
            markSuccess();
        } catch (Exception e) {
            markFailure(e);
        }
    }
    
    @Override
    public <T> CompletableFuture<T> refresh(String key, Class<T> type, Supplier<T> refreshFunction) {
        if (!isCacheAvailable()) {
            logger.trace("Cache unavailable, executing refresh function directly for key: {}", key);
            return CompletableFuture.supplyAsync(refreshFunction);
        }
        
        try {
            CompletableFuture<T> result = delegate.refresh(key, type, refreshFunction);
            markSuccess();
            return result;
        } catch (Exception e) {
            markFailure(e);
            return CompletableFuture.supplyAsync(refreshFunction);
        }
    }
    
    @Override
    public boolean contains(String key) {
        if (!isCacheAvailable()) {
            return false;
        }
        
        try {
            boolean result = delegate.contains(key);
            markSuccess();
            return result;
        } catch (Exception e) {
            markFailure(e);
            return false;
        }
    }
    
    @Override
    public CacheStats getStats() {
        if (!isCacheAvailable()) {
            return CacheStats.builder().build();
        }
        
        try {
            CacheStats stats = delegate.getStats();
            markSuccess();
            return stats;
        } catch (Exception e) {
            markFailure(e);
            return CacheStats.builder().build();
        }
    }
    
    @Override
    public void clear() {
        if (!isCacheAvailable()) {
            logger.trace("Cache unavailable, skipping clear");
            return;
        }
        
        try {
            delegate.clear();
            markSuccess();
        } catch (Exception e) {
            markFailure(e);
        }
    }
    
    @Override
    public void close() {
        try {
            delegate.close();
        } catch (Exception e) {
            logger.warn("Error closing delegate cache", e);
        }
        logger.info("ResilientCacheProvider closed");
    }
    
    /**
     * Check if cache is available (circuit breaker pattern)
     */
    private boolean isCacheAvailable() {
        if (cacheAvailable) {
            return true;
        }
        
        // Check if circuit breaker timeout has elapsed
        long timeSinceFailure = System.currentTimeMillis() - lastFailureTime;
        if (timeSinceFailure > CIRCUIT_BREAKER_TIMEOUT) {
            logger.info("Circuit breaker timeout elapsed, attempting to restore cache");
            cacheAvailable = true;
            return true;
        }
        
        return false;
    }
    
    /**
     * Mark cache operation as successful
     */
    private void markSuccess() {
        if (!cacheAvailable) {
            logger.info("Cache restored after failure");
            cacheAvailable = true;
        }
    }
    
    /**
     * Mark cache operation as failed
     */
    private void markFailure(Exception e) {
        if (cacheAvailable) {
            logger.error("Cache failure detected, entering degraded mode", e);
            cacheAvailable = false;
            lastFailureTime = System.currentTimeMillis();
        } else {
            logger.trace("Cache still unavailable", e);
        }
    }
    
    /**
     * Check if cache is currently in degraded mode
     */
    public boolean isDegraded() {
        return !cacheAvailable;
    }
}
