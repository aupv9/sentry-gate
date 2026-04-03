package com.enterprise.keycloak.federation.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Supplier;

/**
 * Background cache refresh scheduler.
 * Implements stale-while-revalidate pattern with background refresh 30 seconds before expiry.
 */
public class CacheRefreshScheduler {
    
    private static final Logger logger = LoggerFactory.getLogger(CacheRefreshScheduler.class);
    
    private static final Duration REFRESH_BEFORE_EXPIRY = Duration.ofSeconds(30);
    private static final int MAX_RETRY_ATTEMPTS = 3;
    private static final Duration INITIAL_RETRY_DELAY = Duration.ofSeconds(1);
    
    private final CacheProvider cacheProvider;
    private final ScheduledExecutorService scheduler;
    private final Map<String, ScheduledFuture<?>> scheduledRefreshes;
    
    public CacheRefreshScheduler(CacheProvider cacheProvider) {
        this.cacheProvider = cacheProvider;
        this.scheduler = Executors.newScheduledThreadPool(4, r -> {
            Thread thread = new Thread(r, "cache-refresh-scheduler");
            thread.setDaemon(true);
            return thread;
        });
        this.scheduledRefreshes = new ConcurrentHashMap<>();
        
        logger.info("CacheRefreshScheduler initialized");
    }
    
    /**
     * Schedule background refresh for a cache entry.
     * Refresh will occur 30 seconds before TTL expiry.
     * 
     * @param key Cache key
     * @param type Value type
     * @param ttl Time to live
     * @param refreshFunction Function to refresh value
     */
    public <T> void scheduleRefresh(String key, Class<T> type, Duration ttl, Supplier<T> refreshFunction) {
        // Cancel existing refresh if any
        cancelRefresh(key);
        
        // Calculate refresh delay (TTL - 30 seconds)
        long refreshDelaySeconds = Math.max(0, ttl.getSeconds() - REFRESH_BEFORE_EXPIRY.getSeconds());
        
        if (refreshDelaySeconds <= 0) {
            logger.trace("TTL too short for background refresh: key={}, ttl={}", key, ttl);
            return;
        }
        
        // Schedule refresh
        ScheduledFuture<?> future = scheduler.schedule(
                () -> refreshWithRetry(key, type, refreshFunction, ttl),
                refreshDelaySeconds,
                TimeUnit.SECONDS
        );
        
        scheduledRefreshes.put(key, future);
        logger.trace("Scheduled background refresh for key: {} in {}s", key, refreshDelaySeconds);
    }
    
    /**
     * Refresh cache entry with retry logic
     */
    private <T> void refreshWithRetry(String key, Class<T> type, Supplier<T> refreshFunction, Duration ttl) {
        int attempt = 0;
        Duration retryDelay = INITIAL_RETRY_DELAY;
        
        while (attempt < MAX_RETRY_ATTEMPTS) {
            try {
                logger.debug("Refreshing cache for key: {} (attempt {}/{})", key, attempt + 1, MAX_RETRY_ATTEMPTS);
                
                // Execute refresh function
                T value = refreshFunction.get();
                
                // Update cache
                cacheProvider.put(key, value, ttl);
                
                // Schedule next refresh
                scheduleRefresh(key, type, ttl, refreshFunction);
                
                logger.debug("Successfully refreshed cache for key: {}", key);
                return;
                
            } catch (Exception e) {
                attempt++;
                logger.warn("Cache refresh failed for key: {} (attempt {}/{})", key, attempt, MAX_RETRY_ATTEMPTS, e);
                
                if (attempt < MAX_RETRY_ATTEMPTS) {
                    // Wait before retry with exponential backoff
                    try {
                        Thread.sleep(retryDelay.toMillis());
                        retryDelay = retryDelay.multipliedBy(2);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        logger.warn("Cache refresh retry interrupted for key: {}", key);
                        return;
                    }
                }
            }
        }
        
        logger.error("Cache refresh failed after {} attempts for key: {}", MAX_RETRY_ATTEMPTS, key);
    }
    
    /**
     * Cancel scheduled refresh for a key
     * 
     * @param key Cache key
     */
    public void cancelRefresh(String key) {
        ScheduledFuture<?> future = scheduledRefreshes.remove(key);
        if (future != null && !future.isDone()) {
            future.cancel(false);
            logger.trace("Cancelled scheduled refresh for key: {}", key);
        }
    }
    
    /**
     * Get value with stale-while-revalidate pattern.
     * Returns stale value immediately while refreshing in background.
     * 
     * @param key Cache key
     * @param type Value type
     * @param loader Function to load fresh value
     * @param ttl Time to live
     * @return Value (may be stale)
     */
    public <T> T getWithStaleWhileRevalidate(String key, Class<T> type, Supplier<T> loader, Duration ttl) {
        // Try to get from cache
        var cached = cacheProvider.get(key, type);
        
        if (cached.isPresent()) {
            // Return cached value and trigger background refresh if needed
            scheduleRefresh(key, type, ttl, loader);
            return cached.get();
        }
        
        // Cache miss - load synchronously
        logger.debug("Cache miss for key: {}, loading synchronously", key);
        T value = loader.get();
        
        if (value != null) {
            cacheProvider.put(key, value, ttl);
            scheduleRefresh(key, type, ttl, loader);
        }
        
        return value;
    }
    
    /**
     * Shutdown scheduler
     */
    public void shutdown() {
        logger.info("Shutting down CacheRefreshScheduler");
        
        // Cancel all scheduled refreshes
        scheduledRefreshes.values().forEach(future -> future.cancel(false));
        scheduledRefreshes.clear();
        
        // Shutdown scheduler
        scheduler.shutdown();
        
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        
        logger.info("CacheRefreshScheduler shutdown complete");
    }
}
