package com.enterprise.keycloak.federation.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Redis-based distributed cache implementation using Lettuce client.
 * Tier 2 cache with configurable TTL.
 */
public class RedisCacheProvider implements CacheProvider {
    
    private static final Logger logger = LoggerFactory.getLogger(RedisCacheProvider.class);
    
    private static final Duration DEFAULT_TTL = Duration.ofSeconds(3600);
    
    private final RedisClient redisClient;
    private final StatefulRedisConnection<String, String> connection;
    private final RedisCommands<String, String> syncCommands;
    private final ObjectMapper objectMapper;
    private final Duration defaultTtl;
    
    // Statistics tracking
    private final AtomicLong hitCount = new AtomicLong(0);
    private final AtomicLong missCount = new AtomicLong(0);
    
    public RedisCacheProvider(String host, int port) {
        this(host, port, DEFAULT_TTL);
    }
    
    public RedisCacheProvider(String host, int port, Duration defaultTtl) {
        this.defaultTtl = defaultTtl;
        
        RedisURI redisUri = RedisURI.builder()
                .withHost(host)
                .withPort(port)
                .build();
        
        this.redisClient = RedisClient.create(redisUri);
        this.connection = redisClient.connect();
        this.syncCommands = connection.sync();
        
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        
        logger.info("RedisCacheProvider initialized with host={}, port={}, defaultTtl={}", 
                host, port, defaultTtl);
    }
    
    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        try {
            String value = syncCommands.get(key);
            
            if (value == null) {
                missCount.incrementAndGet();
                logger.trace("Redis cache miss for key: {}", key);
                return Optional.empty();
            }
            
            hitCount.incrementAndGet();
            logger.trace("Redis cache hit for key: {}", key);
            
            T deserializedValue = objectMapper.readValue(value, type);
            return Optional.of(deserializedValue);
            
        } catch (Exception e) {
            logger.warn("Error retrieving from Redis cache for key: {}", key, e);
            missCount.incrementAndGet();
            return Optional.empty();
        }
    }
    
    @Override
    public void put(String key, Object value) {
        put(key, value, defaultTtl);
    }
    
    @Override
    public void put(String key, Object value, Duration ttl) {
        try {
            String serializedValue = objectMapper.writeValueAsString(value);
            syncCommands.setex(key, ttl.getSeconds(), serializedValue);
            logger.trace("Cached value in Redis for key: {} with ttl: {}", key, ttl);
        } catch (Exception e) {
            logger.warn("Error putting to Redis cache for key: {}", key, e);
        }
    }
    
    @Override
    public void invalidate(String key) {
        try {
            syncCommands.del(key);
            logger.debug("Invalidated Redis cache key: {}", key);
        } catch (Exception e) {
            logger.warn("Error invalidating Redis cache key: {}", key, e);
        }
    }
    
    @Override
    public void invalidatePattern(String pattern) {
        try {
            // Use Redis SCAN to find matching keys
            var keys = syncCommands.keys(pattern);
            
            if (!keys.isEmpty()) {
                syncCommands.del(keys.toArray(new String[0]));
                logger.debug("Invalidated {} Redis cache keys matching pattern: {}", keys.size(), pattern);
            }
        } catch (Exception e) {
            logger.warn("Error invalidating Redis cache pattern: {}", pattern, e);
        }
    }
    
    @Override
    public <T> CompletableFuture<T> refresh(String key, Class<T> type, java.util.function.Supplier<T> refreshFunction) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                logger.debug("Refreshing Redis cache for key: {}", key);
                T value = refreshFunction.get();
                put(key, value);
                return value;
            } catch (Exception e) {
                logger.error("Error refreshing Redis cache for key: {}", key, e);
                throw new RuntimeException("Redis cache refresh failed", e);
            }
        });
    }
    
    @Override
    public boolean contains(String key) {
        try {
            return syncCommands.exists(key) > 0;
        } catch (Exception e) {
            logger.warn("Error checking Redis cache key existence: {}", key, e);
            return false;
        }
    }
    
    @Override
    public CacheStats getStats() {
        try {
            // Get Redis INFO stats
            String info = syncCommands.info("stats");
            
            // Parse keyspace info for size
            String keyspaceInfo = syncCommands.info("keyspace");
            long size = parseKeyspaceSize(keyspaceInfo);
            
            return CacheStats.builder()
                    .hitCount(hitCount.get())
                    .missCount(missCount.get())
                    .evictionCount(0) // Redis doesn't expose this easily
                    .size(size)
                    .maxSize(-1) // Redis doesn't have a fixed max size
                    .build();
                    
        } catch (Exception e) {
            logger.warn("Error getting Redis cache stats", e);
            return CacheStats.builder()
                    .hitCount(hitCount.get())
                    .missCount(missCount.get())
                    .build();
        }
    }
    
    @Override
    public void clear() {
        try {
            syncCommands.flushdb();
            logger.info("Redis cache cleared");
        } catch (Exception e) {
            logger.warn("Error clearing Redis cache", e);
        }
    }
    
    @Override
    public void close() {
        try {
            connection.close();
            redisClient.shutdown();
            logger.info("RedisCacheProvider closed");
        } catch (Exception e) {
            logger.warn("Error closing Redis connection", e);
        }
    }
    
    /**
     * Parse keyspace size from Redis INFO keyspace output
     */
    private long parseKeyspaceSize(String keyspaceInfo) {
        try {
            // Format: db0:keys=123,expires=45,avg_ttl=3600
            String[] lines = keyspaceInfo.split("\n");
            for (String line : lines) {
                if (line.startsWith("db0:")) {
                    String[] parts = line.split(",");
                    for (String part : parts) {
                        if (part.startsWith("keys=")) {
                            return Long.parseLong(part.substring(5));
                        }
                    }
                }
            }
        } catch (Exception e) {
            logger.trace("Error parsing keyspace size", e);
        }
        return 0;
    }
}
