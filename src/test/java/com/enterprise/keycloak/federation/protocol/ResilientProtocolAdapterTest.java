package com.enterprise.keycloak.federation.protocol;

import com.enterprise.keycloak.federation.cache.CacheProvider;
import com.enterprise.keycloak.federation.cache.LocalCacheProvider;
import com.enterprise.keycloak.federation.registry.IdPConfig;
import com.enterprise.keycloak.federation.resilience.DefaultResilienceProvider;
import com.enterprise.keycloak.federation.resilience.ResilienceProvider;
import com.enterprise.keycloak.federation.router.AuthenticationContext;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Test circuit breaker functionality for IdP communication.
 */
class ResilientProtocolAdapterTest {
    
    private ResilienceProvider resilienceProvider;
    private CacheProvider cacheProvider;
    private CircuitBreakerAlertEmitter alertEmitter;
    private ProtocolAdapter mockAdapter;
    private ResilientProtocolAdapter resilientAdapter;
    private IdPConfig idpConfig;
    
    @BeforeEach
    void setUp() {
        resilienceProvider = new DefaultResilienceProvider(null);
        cacheProvider = new LocalCacheProvider();
        alertEmitter = mock(CircuitBreakerAlertEmitter.class);
        mockAdapter = mock(ProtocolAdapter.class);
        
        when(mockAdapter.getProtocolType()).thenReturn("oidc");
        
        resilientAdapter = new ResilientProtocolAdapter(
                mockAdapter, resilienceProvider, cacheProvider, alertEmitter);
        
        idpConfig = IdPConfig.builder()
                .id("test-idp")
                .protocol("oidc")
                .config(new HashMap<>())
                .build();
    }
    
    @Test
    void testSuccessfulAuthentication() throws ProtocolException {
        // Given
        AuthenticationContext context = AuthenticationContext.builder()
                .emailDomain("test.com")
                .build();
        
        AuthenticationResult expectedResult = AuthenticationResult.builder()
                .success(true)
                .userId("user123")
                .build();
        
        when(mockAdapter.authenticate(any(), any())).thenReturn(expectedResult);
        
        // When
        AuthenticationResult result = resilientAdapter.authenticate(context, idpConfig);
        
        // Then
        assertTrue(result.isSuccess());
        assertEquals("user123", result.getUserId());
        verify(mockAdapter, times(1)).authenticate(context, idpConfig);
        verifyNoInteractions(alertEmitter);
    }
    
    @Test
    void testCircuitBreakerOpensAfterFailures() throws ProtocolException {
        // Given
        AuthenticationContext context = AuthenticationContext.builder()
                .emailDomain("test.com")
                .build();
        
        when(mockAdapter.authenticate(any(), any()))
                .thenThrow(new ProtocolException("oidc", "ERROR", "Connection failed"));
        
        // When - trigger failures to open circuit
        for (int i = 0; i < 10; i++) {
            try {
                resilientAdapter.authenticate(context, idpConfig);
            } catch (Exception e) {
                // Expected
            }
        }
        
        // Then - circuit should be open
        CircuitBreaker circuitBreaker = resilienceProvider.getCircuitBreaker("test-idp");
        assertEquals(CircuitBreaker.State.OPEN, circuitBreaker.getState());
        
        // Verify alert was emitted
        ArgumentCaptor<CircuitBreakerAlert> alertCaptor = ArgumentCaptor.forClass(CircuitBreakerAlert.class);
        verify(alertEmitter, atLeastOnce()).emitAlert(alertCaptor.capture());
        
        CircuitBreakerAlert alert = alertCaptor.getValue();
        assertEquals("test-idp", alert.getIdpId());
        assertEquals("OPEN", alert.getState());
    }
    
    @Test
    void testFallbackWhenCircuitOpen() throws ProtocolException {
        // Given
        AuthenticationContext context = AuthenticationContext.builder()
                .emailDomain("test.com")
                .clientId("test-client")
                .build();
        
        // Open the circuit by forcing failures
        CircuitBreaker circuitBreaker = resilienceProvider.getCircuitBreaker("test-idp");
        circuitBreaker.transitionToOpenState();
        
        // When
        AuthenticationResult result = resilientAdapter.authenticate(context, idpConfig);
        
        // Then - should return fallback result
        assertFalse(result.isSuccess());
        assertNotNull(result.getErrorMessage());
        assertTrue(result.getErrorMessage().contains("temporarily unavailable"));
        
        // Verify alert was emitted for circuit open
        verify(alertEmitter, atLeastOnce()).emitAlert(any(CircuitBreakerAlert.class));
    }
    
    @Test
    void testCachedProfileWhenCircuitOpen() throws ProtocolException {
        // Given
        String accessToken = "test-token";
        UserProfile expectedProfile = UserProfile.builder()
                .userId("user123")
                .email("test@example.com")
                .build();
        
        // First call succeeds and caches profile
        when(mockAdapter.getUserProfile(accessToken, idpConfig)).thenReturn(expectedProfile);
        UserProfile firstResult = resilientAdapter.getUserProfile(accessToken, idpConfig);
        assertEquals("user123", firstResult.getUserId());
        
        // Open the circuit
        CircuitBreaker circuitBreaker = resilienceProvider.getCircuitBreaker("test-idp");
        circuitBreaker.transitionToOpenState();
        
        // When - second call with circuit open
        UserProfile cachedResult = resilientAdapter.getUserProfile(accessToken, idpConfig);
        
        // Then - should return cached profile
        assertNotNull(cachedResult);
        assertEquals("user123", cachedResult.getUserId());
        assertEquals("test@example.com", cachedResult.getEmail());
        
        // Verify alert was emitted
        verify(alertEmitter, atLeastOnce()).emitAlert(any(CircuitBreakerAlert.class));
    }
    
    @Test
    void testCircuitRecovery() throws ProtocolException {
        // Given
        AuthenticationContext context = AuthenticationContext.builder()
                .emailDomain("test.com")
                .build();
        
        AuthenticationResult successResult = AuthenticationResult.builder()
                .success(true)
                .userId("user123")
                .build();
        
        // Simulate failures then success
        AtomicInteger callCount = new AtomicInteger(0);
        when(mockAdapter.authenticate(any(), any())).thenAnswer(invocation -> {
            int count = callCount.incrementAndGet();
            if (count <= 5) {
                throw new ProtocolException("oidc", "ERROR", "Connection failed");
            }
            return successResult;
        });
        
        // When - trigger failures
        for (int i = 0; i < 5; i++) {
            try {
                resilientAdapter.authenticate(context, idpConfig);
            } catch (Exception e) {
                // Expected
            }
        }
        
        CircuitBreaker circuitBreaker = resilienceProvider.getCircuitBreaker("test-idp");
        
        // Circuit should be open or half-open
        assertTrue(circuitBreaker.getState() == CircuitBreaker.State.OPEN ||
                   circuitBreaker.getState() == CircuitBreaker.State.HALF_OPEN);
        
        // Reset circuit to test recovery
        circuitBreaker.reset();
        
        // When - successful call
        AuthenticationResult result = resilientAdapter.authenticate(context, idpConfig);
        
        // Then
        assertTrue(result.isSuccess());
        assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.getState());
    }
    
    @Test
    void testTokenValidationWithCircuitBreaker() throws ProtocolException {
        // Given
        String token = "test-token";
        doNothing().when(mockAdapter).validateToken(token, idpConfig);
        
        // When
        resilientAdapter.validateToken(token, idpConfig);
        
        // Then
        verify(mockAdapter, times(1)).validateToken(token, idpConfig);
        
        // Verify circuit is closed
        CircuitBreaker circuitBreaker = resilienceProvider.getCircuitBreaker("test-idp");
        assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.getState());
    }
    
    @Test
    void testTokenValidationFailsWhenCircuitOpen() {
        // Given
        String token = "test-token";
        CircuitBreaker circuitBreaker = resilienceProvider.getCircuitBreaker("test-idp");
        circuitBreaker.transitionToOpenState();
        
        // When/Then
        assertThrows(ProtocolException.class, () -> {
            resilientAdapter.validateToken(token, idpConfig);
        });
        
        // Verify alert was emitted
        verify(alertEmitter, atLeastOnce()).emitAlert(any(CircuitBreakerAlert.class));
    }
    
    @Test
    void testCircuitBreakerMetrics() throws ProtocolException {
        // Given
        AuthenticationContext context = AuthenticationContext.builder()
                .emailDomain("test.com")
                .build();
        
        when(mockAdapter.authenticate(any(), any()))
                .thenThrow(new ProtocolException("oidc", "ERROR", "Connection failed"));
        
        // When - trigger some failures
        for (int i = 0; i < 3; i++) {
            try {
                resilientAdapter.authenticate(context, idpConfig);
            } catch (Exception e) {
                // Expected
            }
        }
        
        // Then - check metrics
        var metrics = resilienceProvider.getCircuitBreakerMetrics("test-idp");
        assertNotNull(metrics);
        assertTrue(metrics.getFailureCount() > 0);
        assertTrue(metrics.getFailureRate() > 0);
    }
    
    @Test
    void testAlertEmittedOnStateTransition() throws ProtocolException {
        // Given
        AuthenticationContext context = AuthenticationContext.builder()
                .emailDomain("test.com")
                .build();
        
        when(mockAdapter.authenticate(any(), any()))
                .thenThrow(new ProtocolException("oidc", "ERROR", "Connection failed"));
        
        // When - trigger failures to open circuit
        for (int i = 0; i < 10; i++) {
            try {
                resilientAdapter.authenticate(context, idpConfig);
            } catch (Exception e) {
                // Expected
            }
        }
        
        // Then - verify alert was emitted with correct details
        ArgumentCaptor<CircuitBreakerAlert> alertCaptor = ArgumentCaptor.forClass(CircuitBreakerAlert.class);
        verify(alertEmitter, atLeastOnce()).emitAlert(alertCaptor.capture());
        
        boolean foundOpenAlert = alertCaptor.getAllValues().stream()
                .anyMatch(alert -> "OPEN".equals(alert.getState()) && 
                                   "test-idp".equals(alert.getIdpId()));
        
        assertTrue(foundOpenAlert, "Should have emitted OPEN state alert");
    }
    
    @Test
    void testProtocolTypePassthrough() {
        // When
        String protocolType = resilientAdapter.getProtocolType();
        
        // Then
        assertEquals("oidc", protocolType);
    }
}
