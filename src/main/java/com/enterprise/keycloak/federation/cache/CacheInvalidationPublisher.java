package com.enterprise.keycloak.federation.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import io.lettuce.core.pubsub.api.sync.RedisPubSubCommands;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Publisher for cache invalidation events using Redis pub/sub.
 * Broadcasts invalidation events to all cluster nodes.
 */
public class CacheInvalidationPublisher {
    
    private static final Logger logger = LoggerFactory.getLogger(CacheInvalidationPublisher.class);
    
    private static final String CHANNEL_NAME = "federation-cache-invalidation";
    
    private final String nodeId;
    private final RedisClient redisClient;
    private final StatefulRedisPubSubConnection<String, String> pubSubConnection;
    private final RedisPubSubCommands<String, String> pubSubCommands;
    private final ObjectMapper objectMapper;
    private final List<CacheInvalidationListener> listeners;
    
    public CacheInvalidationPublisher(String host, int port) {
        this.nodeId = UUID.randomUUID().toString();
        
        RedisURI redisUri = RedisURI.builder()
                .withHost(host)
                .withPort(port)
                .build();
        
        this.redisClient = RedisClient.create(redisUri);
        this.pubSubConnection = redisClient.connectPubSub();
        this.pubSubCommands = pubSubConnection.sync();
        
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        
        this.listeners = new ArrayList<>();
        
        // Subscribe to invalidation channel
        subscribeToInvalidations();
        
        logger.info("CacheInvalidationPublisher initialized with nodeId={}", nodeId);
    }
    
    /**
     * Subscribe to invalidation events
     */
    private void subscribeToInvalidations() {
        pubSubConnection.addListener(new io.lettuce.core.pubsub.RedisPubSubAdapter<String, String>() {
            @Override
            public void message(String channel, String message) {
                if (CHANNEL_NAME.equals(channel)) {
                    handleInvalidationMessage(message);
                }
            }
        });
        
        pubSubCommands.subscribe(CHANNEL_NAME);
        logger.info("Subscribed to cache invalidation channel: {}", CHANNEL_NAME);
    }
    
    /**
     * Handle incoming invalidation message
     */
    private void handleInvalidationMessage(String message) {
        try {
            CacheInvalidationEvent event = objectMapper.readValue(message, CacheInvalidationEvent.class);
            
            // Ignore events from this node
            if (nodeId.equals(event.getNodeId())) {
                logger.trace("Ignoring invalidation event from self: {}", event);
                return;
            }
            
            logger.debug("Received cache invalidation event: type={}, key={}, from={}", 
                    event.getType(), event.getKey(), event.getNodeId());
            
            // Notify listeners
            for (CacheInvalidationListener listener : listeners) {
                try {
                    listener.onInvalidation(event);
                } catch (Exception e) {
                    logger.warn("Error notifying invalidation listener", e);
                }
            }
            
        } catch (Exception e) {
            logger.error("Error handling invalidation message: {}", message, e);
        }
    }
    
    /**
     * Publish key invalidation event
     * 
     * @param key Cache key to invalidate
     */
    public void publishKeyInvalidation(String key) {
        CacheInvalidationEvent event = CacheInvalidationEvent.key(key, nodeId);
        publishEvent(event);
    }
    
    /**
     * Publish pattern invalidation event
     * 
     * @param pattern Cache key pattern to invalidate
     */
    public void publishPatternInvalidation(String pattern) {
        CacheInvalidationEvent event = CacheInvalidationEvent.pattern(pattern, nodeId);
        publishEvent(event);
    }
    
    /**
     * Publish clear all event
     */
    public void publishClearAll() {
        CacheInvalidationEvent event = CacheInvalidationEvent.clear(nodeId);
        publishEvent(event);
    }
    
    /**
     * Publish invalidation event to all nodes
     */
    private void publishEvent(CacheInvalidationEvent event) {
        try {
            String message = objectMapper.writeValueAsString(event);
            pubSubCommands.publish(CHANNEL_NAME, message);
            
            logger.debug("Published cache invalidation event: type={}, key={}", 
                    event.getType(), event.getKey());
            
        } catch (Exception e) {
            logger.error("Error publishing invalidation event", e);
        }
    }
    
    /**
     * Add invalidation listener
     * 
     * @param listener Listener to add
     */
    public void addListener(CacheInvalidationListener listener) {
        listeners.add(listener);
        logger.debug("Added cache invalidation listener: {}", listener.getClass().getSimpleName());
    }
    
    /**
     * Remove invalidation listener
     * 
     * @param listener Listener to remove
     */
    public void removeListener(CacheInvalidationListener listener) {
        listeners.remove(listener);
        logger.debug("Removed cache invalidation listener: {}", listener.getClass().getSimpleName());
    }
    
    /**
     * Get node ID
     */
    public String getNodeId() {
        return nodeId;
    }
    
    /**
     * Close publisher
     */
    public void close() {
        try {
            pubSubCommands.unsubscribe(CHANNEL_NAME);
            pubSubConnection.close();
            redisClient.shutdown();
            logger.info("CacheInvalidationPublisher closed");
        } catch (Exception e) {
            logger.warn("Error closing CacheInvalidationPublisher", e);
        }
    }
}
