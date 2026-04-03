package com.enterprise.keycloak.federation.cache;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for LocalCacheProvider
 */
class LocalCacheProviderTest {
    
    private LocalCacheProvider cacheProvider;
    
    @BeforeEach
    void setUp() {
        cacheProvider = new LocalCacheProvider(100, Duration.ofSeconds(5));
    }
    
    @AfterEach
    void tearDown() {
        if (cacheProvider != null) {
            cacheProvider.close();
        }
    }
    
    @Test
    void shouldPutAndGetValue() {
        // Given
        String key = "test-key";
        String value = "test-value";
        
        // When
        cacheProvider.put(key, value);
        Optional<String> result = cacheProvider.get(key, String.class);
        
        // Then
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(value);
    }
    
    @Test
    void shouldReturnEmptyForMissingKey() {
        // Given
        String key = "non-existent-key";
        
        // When
        Optional<String> result = cacheProvider.get(key, String.class);
        
        // Then
        assertThat(result).isEmpty();
    }
    
    @Test
    void shouldInvalidateKey() {
        // Given
        String key = "test-key";
        String value = "test-value";
        cacheProvider.put(key, value);
        
        // When
        cacheProvider.invalidate(key);
        Optional<String> result = cacheProvider.get(key, String.class);
        
        // Then
        assertThat(result).isEmpty();
    }
    
    @Test
    void shouldInvalidatePattern() {
        // Given
        cacheProvider.put("idp:metadata:azure", "azure-config");
        cacheProvider.put("idp:metadata:google", "google-config");
        cacheProvider.put("routing:rules:realm1", "rules");
        
        // When
        cacheProvider.invalidatePattern("idp:metadata:*");
        
        // Then
        assertThat(cacheProvider.get("idp:metadata:azure", String.class)).isEmpty();
        assertThat(cacheProvider.get("idp:metadata:google", String.class)).isEmpty();
        assertThat(cacheProvider.get("routing:rules:realm1", String.class)).isPresent();
    }
    
    @Test
    void shouldCheckContains() {
        // Given
        String key = "test-key";
        String value = "test-value";
        
        // When
        cacheProvider.put(key, value);
        
        // Then
        assertThat(cacheProvider.contains(key)).isTrue();
        assertThat(cacheProvider.contains("non-existent")).isFalse();
    }
    
    @Test
    void shouldGetStats() {
        // Given
        cacheProvider.put("key1", "value1");
        cacheProvider.put("key2", "value2");
        cacheProvider.get("key1", String.class); // hit
        cacheProvider.get("key3", String.class); // miss
        
        // When
        CacheStats stats = cacheProvider.getStats();
        
        // Then
        assertThat(stats.getHitCount()).isGreaterThan(0);
        assertThat(stats.getMissCount()).isGreaterThan(0);
        assertThat(stats.getSize()).isEqualTo(2);
    }
    
    @Test
    void shouldClearCache() {
        // Given
        cacheProvider.put("key1", "value1");
        cacheProvider.put("key2", "value2");
        
        // When
        cacheProvider.clear();
        
        // Then
        assertThat(cacheProvider.get("key1", String.class)).isEmpty();
        assertThat(cacheProvider.get("key2", String.class)).isEmpty();
    }
}
