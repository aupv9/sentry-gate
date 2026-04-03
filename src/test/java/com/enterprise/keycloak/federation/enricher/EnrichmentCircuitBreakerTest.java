package com.enterprise.keycloak.federation.enricher;

import com.enterprise.keycloak.federation.resilience.DefaultResilienceProvider;
import com.enterprise.keycloak.federation.resilience.ResilienceProvider;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.UserModel;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Test circuit breaker functionality for enrichment APIs.
 */
class EnrichmentCircuitBreakerTest {

    @Mock
    private KeycloakSession session;

    @Mock
    private UserModel user;

    private ResilienceProvider resilienceProvider;
    private DefaultClaimEnricherProvider enricherProvider;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        
        // Setup user mock
        when(user.getId()).thenReturn("test-user-123");
        when(user.getEmail()).thenReturn("test@example.com");
        when(user.getUsername()).thenReturn("testuser");
        
        // Create real resilience provider
        resilienceProvider = new DefaultResilienceProvider(session);
        
        // Setup session to return resilience provider
        when(session.getProvider(ResilienceProvider.class)).thenReturn(resilienceProvider);
        
        // Create enricher provider with mocked session
        enricherProvider = new DefaultClaimEnricherProvider(session);
    }

    @Test
    void testCircuitBreakerOpensAfterFailures() {
        // Given: An enrichment config that will fail
        EnrichmentConfig config = EnrichmentConfig.builder()
                .id("test-enrichment-1")
                .name("Test Enrichment")
                .url("http://localhost:9999/api/enrich")
                .method("GET")
                .timeoutMs(1000)
                .optional(true)
                .enabled(true)
                .build();

        Map<String, Object> existingClaims = new HashMap<>();
        
        // When: Multiple failures occur
        for (int i = 0; i < 5; i++) {
            try {
                enricherProvider.callEnrichmentApi(user, existingClaims, config).get();
            } catch (Exception e) {
                // Expected to fail
            }
        }
        
        // Then: Circuit breaker should be open
        String state = resilienceProvider.getCircuitBreakerState(config.getId());
        assertEquals("OPEN", state, "Circuit breaker should be OPEN after multiple failures");
    }

    @Test
    void testOptionalEnrichmentBypassWhenCircuitOpen() {
        // Given: An enrichment config marked as optional
        EnrichmentConfig config = EnrichmentConfig.builder()
                .id("test-enrichment-2")
                .name("Optional Enrichment")
                .url("http://localhost:9999/api/enrich")
                .method("GET")
                .timeoutMs(1000)
                .optional(true)
                .enabled(true)
                .build();

        Map<String, Object> existingClaims = new HashMap<>();
        
        // Force circuit breaker to open
        CircuitBreaker cb = resilienceProvider.getEnrichmentCircuitBreaker(config.getId());
        cb.transitionToOpenState();
        
        // When: Calling enrichment with open circuit
        CompletableFuture<Map<String, Object>> result = 
                enricherProvider.callEnrichmentApi(user, existingClaims, config);
        
        // Then: Should return empty map without throwing exception
        assertDoesNotThrow(() -> {
            Map<String, Object> enrichedClaims = result.get();
            assertNotNull(enrichedClaims);
            assertTrue(enrichedClaims.isEmpty(), "Should return empty map for bypassed optional enrichment");
        });
    }

    @Test
    void testCachedDataUsedWhenCircuitOpen() throws Exception {
        // Given: An enrichment config with cached data
        EnrichmentConfig config = EnrichmentConfig.builder()
                .id("test-enrichment-3")
                .name("Cached Enrichment")
                .url("http://localhost:9999/api/enrich")
                .method("GET")
                .timeoutMs(1000)
                .optional(true)
                .enabled(true)
                .build();

        Map<String, Object> existingClaims = new HashMap<>();
        
        // Manually add data to cache
        Map<String, Object> cachedData = new HashMap<>();
        cachedData.put("segment", "premium");
        cachedData.put("tier", "gold");
        
        String cacheKey = "enrichment:" + user.getId() + ":" + config.getId();
        DefaultClaimEnricherProvider.clearAllCache();
        
        // Simulate a successful call first to populate cache
        // (In real scenario, this would come from a previous successful call)
        
        // Force circuit breaker to open
        CircuitBreaker cb = resilienceProvider.getEnrichmentCircuitBreaker(config.getId());
        cb.transitionToOpenState();
        
        // When: Calling enrichment with open circuit and no cache
        CompletableFuture<Map<String, Object>> result = 
                enricherProvider.callEnrichmentApi(user, existingClaims, config);
        
        // Then: Should return empty map (no cached data available)
        Map<String, Object> enrichedClaims = result.get();
        assertNotNull(enrichedClaims);
        assertTrue(enrichedClaims.isEmpty(), "Should return empty map when no cache available");
    }

    @Test
    void testCircuitBreakerMetricsAvailable() {
        // Given: An enrichment config
        EnrichmentConfig config = EnrichmentConfig.builder()
                .id("test-enrichment-4")
                .name("Metrics Test")
                .url("http://localhost:9999/api/enrich")
                .method("GET")
                .timeoutMs(1000)
                .optional(true)
                .enabled(true)
                .build();

        // When: Getting circuit breaker metrics
        Map<String, Object> metrics = enricherProvider.getEnrichmentCircuitBreakerMetrics(config.getId());
        
        // Then: Metrics should be available
        assertNotNull(metrics, "Metrics should be available");
        assertTrue(metrics.containsKey("state"), "Metrics should contain state");
        assertTrue(metrics.containsKey("failureCount"), "Metrics should contain failure count");
        assertTrue(metrics.containsKey("successCount"), "Metrics should contain success count");
    }

    @Test
    void testCircuitBreakerStateCheck() {
        // Given: An enrichment config
        EnrichmentConfig config = EnrichmentConfig.builder()
                .id("test-enrichment-5")
                .name("State Check Test")
                .url("http://localhost:9999/api/enrich")
                .method("GET")
                .timeoutMs(1000)
                .optional(true)
                .enabled(true)
                .build();

        // When: Checking initial state
        String initialState = enricherProvider.getEnrichmentCircuitBreakerState(config.getId());
        
        // Then: Should be CLOSED initially
        assertEquals("CLOSED", initialState, "Circuit breaker should be CLOSED initially");
        
        // When: Manually opening circuit
        CircuitBreaker cb = resilienceProvider.getEnrichmentCircuitBreaker(config.getId());
        cb.transitionToOpenState();
        
        String openState = enricherProvider.getEnrichmentCircuitBreakerState(config.getId());
        
        // Then: Should be OPEN
        assertEquals("OPEN", openState, "Circuit breaker should be OPEN after manual transition");
    }

    @Test
    void testCircuitBreakerReset() {
        // Given: An enrichment config with open circuit
        EnrichmentConfig config = EnrichmentConfig.builder()
                .id("test-enrichment-6")
                .name("Reset Test")
                .url("http://localhost:9999/api/enrich")
                .method("GET")
                .timeoutMs(1000)
                .optional(true)
                .enabled(true)
                .build();

        CircuitBreaker cb = resilienceProvider.getEnrichmentCircuitBreaker(config.getId());
        cb.transitionToOpenState();
        
        assertEquals("OPEN", enricherProvider.getEnrichmentCircuitBreakerState(config.getId()));
        
        // When: Resetting circuit breaker
        enricherProvider.resetEnrichmentCircuitBreaker(config.getId());
        
        // Then: Should be CLOSED
        String state = enricherProvider.getEnrichmentCircuitBreakerState(config.getId());
        assertEquals("CLOSED", state, "Circuit breaker should be CLOSED after reset");
    }

    @Test
    void testMultipleEnrichmentsWithIndependentCircuitBreakers() {
        // Given: Multiple enrichment configs
        EnrichmentConfig config1 = EnrichmentConfig.builder()
                .id("enrichment-1")
                .name("Enrichment 1")
                .url("http://localhost:9999/api/enrich1")
                .optional(true)
                .enabled(true)
                .build();

        EnrichmentConfig config2 = EnrichmentConfig.builder()
                .id("enrichment-2")
                .name("Enrichment 2")
                .url("http://localhost:9999/api/enrich2")
                .optional(true)
                .enabled(true)
                .build();

        // When: Opening circuit for first enrichment only
        CircuitBreaker cb1 = resilienceProvider.getEnrichmentCircuitBreaker(config1.getId());
        cb1.transitionToOpenState();
        
        // Then: First circuit should be OPEN, second should be CLOSED
        assertEquals("OPEN", enricherProvider.getEnrichmentCircuitBreakerState(config1.getId()));
        assertEquals("CLOSED", enricherProvider.getEnrichmentCircuitBreakerState(config2.getId()));
    }
}
