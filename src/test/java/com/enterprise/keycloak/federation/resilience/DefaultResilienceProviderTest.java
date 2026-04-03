package com.enterprise.keycloak.federation.resilience;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.models.KeycloakSession;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for DefaultResilienceProvider
 */
class DefaultResilienceProviderTest {
    
    @Mock
    private KeycloakSession session;
    
    private DefaultResilienceProvider resilienceProvider;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        resilienceProvider = new DefaultResilienceProvider(session);
    }
    
    @Test
    void shouldExecuteSuccessfulOperationWithCircuitBreaker() {
        // Given
        String idpId = "test-idp";
        
        // When
        String result = resilienceProvider.executeWithCircuitBreaker(idpId, () -> "success");
        
        // Then
        assertThat(result).isEqualTo("success");
        assertThat(resilienceProvider.getCircuitBreakerState(idpId)).isEqualTo("CLOSED");
    }
    
    @Test
    void shouldOpenCircuitBreakerAfterFailures() {
        // Given
        String idpId = "failing-idp";
        AtomicInteger attempts = new AtomicInteger(0);
        
        // When - Execute multiple failing operations
        for (int i = 0; i < 10; i++) {
            try {
                resilienceProvider.executeWithCircuitBreaker(idpId, () -> {
                    attempts.incrementAndGet();
                    throw new RuntimeException("IdP failure");
                });
            } catch (Exception e) {
                // Expected
            }
        }
        
        // Then - Circuit should eventually open
        String state = resilienceProvider.getCircuitBreakerState(idpId);
        assertThat(state).isIn("OPEN", "HALF_OPEN");
    }
    
    @Test
    void shouldRetryFailedOperations() {
        // Given
        String idpId = "retry-idp";
        AtomicInteger attempts = new AtomicInteger(0);
        
        // When
        String result = resilienceProvider.executeWithCircuitBreakerAndRetry(idpId, () -> {
            int attempt = attempts.incrementAndGet();
            if (attempt < 3) {
                throw new RuntimeException("Temporary failure");
            }
            return "success-after-retry";
        });
        
        // Then
        assertThat(result).isEqualTo("success-after-retry");
        assertThat(attempts.get()).isEqualTo(3);
    }
    
    @Test
    void shouldHandleOptionalEnrichmentWhenCircuitOpen() {
        // Given
        String enricherId = "optional-enricher";
        
        // Force circuit to open
        resilienceProvider.openCircuitBreaker(enricherId);
        
        // When
        String result = resilienceProvider.executeEnrichment(
                enricherId,
                () -> "enrichment-data",
                true // optional
        );
        
        // Then - Should return null for optional enrichment when circuit is open
        assertThat(result).isNull();
    }
    
    @Test
    void shouldThrowExceptionForRequiredEnrichmentWhenCircuitOpen() {
        // Given
        String enricherId = "required-enricher";
        
        // Force circuit to open
        resilienceProvider.openCircuitBreaker(enricherId);
        
        // When/Then - Should throw exception for required enrichment
        assertThatThrownBy(() -> 
                resilienceProvider.executeEnrichment(
                        enricherId,
                        () -> "enrichment-data",
                        false // required
                )
        ).isInstanceOf(ResilienceException.class);
    }
    
    @Test
    void shouldGetCircuitBreakerMetrics() {
        // Given
        String idpId = "metrics-idp";
        
        // Execute some operations
        resilienceProvider.executeWithCircuitBreaker(idpId, () -> "success");
        
        // When
        CircuitBreakerMetrics metrics = resilienceProvider.getCircuitBreakerMetrics(idpId);
        
        // Then
        assertThat(metrics).isNotNull();
        assertThat(metrics.getState()).isEqualTo("CLOSED");
        assertThat(metrics.getSuccessCount()).isGreaterThan(0);
    }
    
    @Test
    void shouldResetCircuitBreaker() {
        // Given
        String idpId = "reset-idp";
        
        // Open the circuit
        resilienceProvider.openCircuitBreaker(idpId);
        assertThat(resilienceProvider.getCircuitBreakerState(idpId)).isEqualTo("OPEN");
        
        // When
        resilienceProvider.resetCircuitBreaker(idpId);
        
        // Then
        assertThat(resilienceProvider.getCircuitBreakerState(idpId)).isEqualTo("CLOSED");
    }
}
