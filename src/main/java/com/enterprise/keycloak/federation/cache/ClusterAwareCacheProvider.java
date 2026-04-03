package com.enterprise.keycloak.federation.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Cluster-aware cache provider with pub/sub invalidation.
 * Wraps a cache provider and adds cluster synchronization.
 */
public class ClusterAwareCacheProvider implements CacheProvider, CacheInvalidationListener {
    
    private static final Logger logger = LoggerFactory.getLogger(ClusterAwareCacheProvider.class);
    
    private final CacheProvider delegate;
    private final CacheInvalidationPublisher invalidationPublisher;
    private final boolean clusterEnabled;
    
    /**
     * Create cluster-aware cache with invalidation publisher
     */
    public ClusterAwareCacheProvider(CacheProvider delegate, CacheInvalidationPublisher invalidationPublisher) {
        this.delegate = delegate;
        this.invalidationPublisher = invalidationPublisher;
        this.clusterEnabled = invalidationPublisher != null;
        
        if (clusterEnabled) {
            invalidationPublisher.addListener(this);
            logger.info("ClusterAwareCacheProvider initialized with cluster support");
        } else {
            logger.info("ClusterAwareCacheProvider initialized without cluster support");
        }
    }
    
    /**
     * Create non-clustered cache
     */
    public ClusterAwareCacheProvider(CacheProvider delegate) {
        this(delegate, null);
    }
    
    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        return delegate.get(key, type);
    }
    
    @Override
    public void put(String key, Object value) {
        delegate.put(key, value);
    }
    
    @Override
    public void put(String key, Object value, Duration ttl) {
        delegate.put(key, value, ttl);
    }
    
    @Override
    public void invalidate(String key) {
        // Invalidate locally
        delegate.invalidate(key);
        
        // Broadcast to cluster
        if (clusterEnabled) {
            invalidationPublisher.publishKeyInvalidation(key);
        }
    }
    
    @Override
    public void invalidatePattern(String pattern) {
        // Invalidate locally
        delegate.invalidatePattern(pattern);
        
        // Broadcast to cluster
        if (clusterEnabled) {
            invalidationPublisher.publishPatternInvalidation(pattern);
        }
    }
    
    @Override
    public <T> CompletableFuture<T> refresh(String key, Class<T> type, Supplier<T> refreshFunction) {
        return delegate.refresh(key, type, refreshFunction);
    }
    
    @Override
    public boolean contains(String key) {
        return delegate.contains(key);
    }
    
    @Override
    public CacheStats getStats() {
        return delegate.getStats();
    }
    
    @Override
    public void clear() {
        // Clear locally
        delegate.clear();
        
        // Broadcast to cluster
        if (clusterEnabled) {
            invalidationPublisher.publishClearAll();
        }
    }
    
    @Override
    public void close() {
        if (clusterEnabled) {
            invalidationPublisher.removeListener(this);
            invalidationPublisher.close();
        }
        delegate.close();
        logger.info("ClusterAwareCacheProvider closed");
    }
    
    /**
     * Handle invalidation events from other cluster nodes
     */
    @Override
    public void onInvalidation(CacheInvalidationEvent event) {
        logger.debug("Handling cluster invalidation event: type={}, key={}, from={}", 
                event.getType(), event.getKey(), event.getNodeId());
        
        try {
            switch (event.getType()) {
                case KEY:
                    delegate.invalidate(event.getKey());
                    break;
                    
                case PATTERN:
                    delegate.invalidatePattern(event.getKey());
                    break;
                    
                case CLEAR:
                    delegate.clear();
                    break;
                    
                default:
                    logger.warn("Unknown invalidation type: {}", event.getType());
            }
        } catch (Exception e) {
            logger.error("Error handling cluster invalidation event", e);
        }
    }
}
