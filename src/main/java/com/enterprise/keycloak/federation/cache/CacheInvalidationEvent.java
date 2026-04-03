package com.enterprise.keycloak.federation.cache;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Cache invalidation event for pub/sub synchronization across cluster nodes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CacheInvalidationEvent {
    
    /**
     * Type of invalidation
     */
    public enum InvalidationType {
        KEY,        // Single key invalidation
        PATTERN,    // Pattern-based invalidation
        CLEAR       // Clear all cache
    }
    
    /**
     * Invalidation type
     */
    private InvalidationType type;
    
    /**
     * Cache key or pattern to invalidate
     */
    private String key;
    
    /**
     * Node ID that triggered the invalidation
     */
    private String nodeId;
    
    /**
     * Timestamp of the event
     */
    private Instant timestamp;
    
    /**
     * Create key invalidation event
     */
    public static CacheInvalidationEvent key(String key, String nodeId) {
        return CacheInvalidationEvent.builder()
                .type(InvalidationType.KEY)
                .key(key)
                .nodeId(nodeId)
                .timestamp(Instant.now())
                .build();
    }
    
    /**
     * Create pattern invalidation event
     */
    public static CacheInvalidationEvent pattern(String pattern, String nodeId) {
        return CacheInvalidationEvent.builder()
                .type(InvalidationType.PATTERN)
                .key(pattern)
                .nodeId(nodeId)
                .timestamp(Instant.now())
                .build();
    }
    
    /**
     * Create clear all event
     */
    public static CacheInvalidationEvent clear(String nodeId) {
        return CacheInvalidationEvent.builder()
                .type(InvalidationType.CLEAR)
                .nodeId(nodeId)
                .timestamp(Instant.now())
                .build();
    }
}
