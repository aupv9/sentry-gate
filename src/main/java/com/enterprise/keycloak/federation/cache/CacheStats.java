package com.enterprise.keycloak.federation.cache;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Cache statistics for monitoring and observability
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CacheStats {
    
    /**
     * Total number of cache hits
     */
    private long hitCount;
    
    /**
     * Total number of cache misses
     */
    private long missCount;
    
    /**
     * Total number of cache evictions
     */
    private long evictionCount;
    
    /**
     * Current cache size (number of entries)
     */
    private long size;
    
    /**
     * Maximum cache size
     */
    private long maxSize;
    
    /**
     * Calculate hit ratio
     * 
     * @return Hit ratio (0.0 to 1.0)
     */
    public double getHitRatio() {
        long total = hitCount + missCount;
        return total == 0 ? 0.0 : (double) hitCount / total;
    }
    
    /**
     * Calculate miss ratio
     * 
     * @return Miss ratio (0.0 to 1.0)
     */
    public double getMissRatio() {
        return 1.0 - getHitRatio();
    }
}
