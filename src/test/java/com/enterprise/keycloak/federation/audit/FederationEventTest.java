package com.enterprise.keycloak.federation.audit;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for FederationEvent model
 */
class FederationEventTest {
    
    @Test
    void shouldCreateRouteDecisionEvent() {
        // When
        FederationEvent event = FederationEvent.routeDecision(
                "test-realm",
                "web-app",
                "company.com",
                "azure-ad",
                "rule-1",
                "trace-123",
                15L
        );
        
        // Then
        assertThat(event).isNotNull();
        assertThat(event.getEventType()).isEqualTo(FederationEventType.FEDERATION_ROUTE_DECISION);
        assertThat(event.getRealm()).isEqualTo("test-realm");
        assertThat(event.getClientId()).isEqualTo("web-app");
        assertThat(event.getEmailDomain()).isEqualTo("company.com");
        assertThat(event.getIdpId()).isEqualTo("azure-ad");
        assertThat(event.getCorrelationId()).isEqualTo("trace-123");
        assertThat(event.getDurationMs()).isEqualTo(15L);
        assertThat(event.getSuccess()).isTrue();
        assertThat(event.getDetails()).containsEntry("matchedRule", "rule-1");
    }
    
    @Test
    void shouldCreateAuthSuccessEvent() {
        // When
        FederationEvent event = FederationEvent.authSuccess(
                "test-realm",
                "user-123",
                "web-app",
                "azure-ad",
                "192.168.1.1",
                "trace-456",
                250L
        );
        
        // Then
        assertThat(event).isNotNull();
        assertThat(event.getEventType()).isEqualTo(FederationEventType.FEDERATION_AUTH_SUCCESS);
        assertThat(event.getRealm()).isEqualTo("test-realm");
        assertThat(event.getUserId()).isEqualTo("user-123");
        assertThat(event.getClientId()).isEqualTo("web-app");
        assertThat(event.getIdpId()).isEqualTo("azure-ad");
        assertThat(event.getIpAddress()).isEqualTo("192.168.1.1");
        assertThat(event.getCorrelationId()).isEqualTo("trace-456");
        assertThat(event.getDurationMs()).isEqualTo(250L);
        assertThat(event.getSuccess()).isTrue();
    }
    
    @Test
    void shouldCreateAuthFailureEvent() {
        // When
        FederationEvent event = FederationEvent.authFailure(
                "test-realm",
                "user-123",
                "web-app",
                "azure-ad",
                "192.168.1.1",
                "trace-789",
                "Invalid credentials",
                "AUTH_FAILED"
        );
        
        // Then
        assertThat(event).isNotNull();
        assertThat(event.getEventType()).isEqualTo(FederationEventType.FEDERATION_AUTH_FAILURE);
        assertThat(event.getSuccess()).isFalse();
        assertThat(event.getErrorMessage()).isEqualTo("Invalid credentials");
        assertThat(event.getErrorCode()).isEqualTo("AUTH_FAILED");
    }
    
    @Test
    void shouldCreateCircuitOpenedEvent() {
        // When
        FederationEvent event = FederationEvent.circuitOpened(
                "test-realm",
                "azure-ad",
                "Too many failures",
                5
        );
        
        // Then
        assertThat(event).isNotNull();
        assertThat(event.getEventType()).isEqualTo(FederationEventType.FEDERATION_CIRCUIT_OPENED);
        assertThat(event.getIdpId()).isEqualTo("azure-ad");
        assertThat(event.getSuccess()).isFalse();
        assertThat(event.getErrorMessage()).isEqualTo("Too many failures");
        assertThat(event.getDetails()).containsEntry("failureCount", 5);
        assertThat(event.getDetails()).containsEntry("state", "OPEN");
    }
    
    @Test
    void shouldGenerateUniqueEventIds() {
        // When
        FederationEvent event1 = FederationEvent.builder()
                .eventType(FederationEventType.FEDERATION_AUTH_SUCCESS)
                .build();
        
        FederationEvent event2 = FederationEvent.builder()
                .eventType(FederationEventType.FEDERATION_AUTH_SUCCESS)
                .build();
        
        // Then
        assertThat(event1.getEventId()).isNotNull();
        assertThat(event2.getEventId()).isNotNull();
        assertThat(event1.getEventId()).isNotEqualTo(event2.getEventId());
    }
    
    @Test
    void shouldSetTimestampAutomatically() {
        // When
        FederationEvent event = FederationEvent.builder()
                .eventType(FederationEventType.FEDERATION_AUTH_SUCCESS)
                .build();
        
        // Then
        assertThat(event.getTimestamp()).isNotNull();
    }
}
