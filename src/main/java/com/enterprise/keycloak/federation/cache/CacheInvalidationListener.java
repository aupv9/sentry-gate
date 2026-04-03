package com.enterprise.keycloak.federation.cache;

/**
 * Listener interface for cache invalidation events.
 * Used for pub/sub pattern to synchronize cache invalidation across cluster nodes.
 */
public interface CacheInvalidationListener {
    
    /**
     * Handle cache invalidation event
     * 
     * @param event Invalidation event
     */
    void onInvalidation(CacheInvalidationEvent event);
}
