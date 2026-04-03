package com.enterprise.keycloak.federation.audit;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.InstantDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.InstantSerializer;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Federation event model for audit streaming
 * 
 * Represents a single federation-related event with complete context
 * for security monitoring and compliance.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FederationEvent {
    
    /**
     * Unique event identifier
     */
    @Builder.Default
    private String eventId = UUID.randomUUID().toString();
    
    /**
     * Type of federation event
     */
    private FederationEventType eventType;
    
    /**
     * Timestamp when event occurred
     */
    @Builder.Default
    @JsonSerialize(using = InstantSerializer.class)
    @JsonDeserialize(using = InstantDeserializer.class)
    private Instant timestamp = Instant.now();
    
    /**
     * Keycloak realm where event occurred
     */
    private String realm;
    
    /**
     * User identifier (if applicable)
     */
    private String userId;
    
    /**
     * Client application identifier
     */
    private String clientId;
    
    /**
     * IdP identifier involved in event
     */
    private String idpId;
    
    /**
     * IP address of request origin
     */
    private String ipAddress;
    
    /**
     * Correlation ID for distributed tracing
     */
    private String correlationId;
    
    /**
     * Session ID for tracking user session
     */
    private String sessionId;
    
    /**
     * Email domain extracted from user context
     */
    private String emailDomain;
    
    /**
     * Success/failure status
     */
    private Boolean success;
    
    /**
     * Error message if event represents a failure
     */
    private String errorMessage;
    
    /**
     * Error code for categorizing failures
     */
    private String errorCode;
    
    /**
     * Additional event-specific details
     */
    private Map<String, Object> details;
    
    /**
     * Duration of operation in milliseconds (if applicable)
     */
    private Long durationMs;
    
    /**
     * Create a route decision event
     */
    public static FederationEvent routeDecision(String realm, String clientId, String emailDomain,
                                                 String selectedIdpId, String matchedRule, 
                                                 String correlationId, long durationMs) {
        return FederationEvent.builder()
                .eventType(FederationEventType.FEDERATION_ROUTE_DECISION)
                .realm(realm)
                .clientId(clientId)
                .emailDomain(emailDomain)
                .idpId(selectedIdpId)
                .correlationId(correlationId)
                .success(true)
                .durationMs(durationMs)
                .details(Map.of(
                        "matchedRule", matchedRule != null ? matchedRule : "default",
                        "routingStrategy", matchedRule != null ? "rule-based" : "default-fallback"
                ))
                .build();
    }
    
    /**
     * Create an authentication success event
     */
    public static FederationEvent authSuccess(String realm, String userId, String clientId,
                                               String idpId, String ipAddress, String correlationId,
                                               long durationMs) {
        return FederationEvent.builder()
                .eventType(FederationEventType.FEDERATION_AUTH_SUCCESS)
                .realm(realm)
                .userId(userId)
                .clientId(clientId)
                .idpId(idpId)
                .ipAddress(ipAddress)
                .correlationId(correlationId)
                .success(true)
                .durationMs(durationMs)
                .build();
    }
    
    /**
     * Create an authentication failure event
     */
    public static FederationEvent authFailure(String realm, String userId, String clientId,
                                               String idpId, String ipAddress, String correlationId,
                                               String errorMessage, String errorCode) {
        return FederationEvent.builder()
                .eventType(FederationEventType.FEDERATION_AUTH_FAILURE)
                .realm(realm)
                .userId(userId)
                .clientId(clientId)
                .idpId(idpId)
                .ipAddress(ipAddress)
                .correlationId(correlationId)
                .success(false)
                .errorMessage(errorMessage)
                .errorCode(errorCode)
                .build();
    }
    
    /**
     * Create a token enrichment event
     */
    public static FederationEvent tokenEnriched(String realm, String userId, String correlationId,
                                                 int enrichersApplied, long durationMs) {
        return FederationEvent.builder()
                .eventType(FederationEventType.FEDERATION_TOKEN_ENRICHED)
                .realm(realm)
                .userId(userId)
                .correlationId(correlationId)
                .success(true)
                .durationMs(durationMs)
                .details(Map.of(
                        "enrichersApplied", enrichersApplied
                ))
                .build();
    }
    
    /**
     * Create a circuit breaker opened event
     */
    public static FederationEvent circuitOpened(String realm, String idpId, String reason,
                                                 int failureCount) {
        return FederationEvent.builder()
                .eventType(FederationEventType.FEDERATION_CIRCUIT_OPENED)
                .realm(realm)
                .idpId(idpId)
                .success(false)
                .errorMessage(reason)
                .details(Map.of(
                        "failureCount", failureCount,
                        "state", "OPEN"
                ))
                .build();
    }
    
    /**
     * Create a circuit breaker closed event
     */
    public static FederationEvent circuitClosed(String realm, String idpId) {
        return FederationEvent.builder()
                .eventType(FederationEventType.FEDERATION_CIRCUIT_CLOSED)
                .realm(realm)
                .idpId(idpId)
                .success(true)
                .details(Map.of(
                        "state", "CLOSED"
                ))
                .build();
    }
    
    /**
     * Create an IdP registered event
     */
    public static FederationEvent idpRegistered(String realm, String idpId, String protocol,
                                                 String adminUserId) {
        return FederationEvent.builder()
                .eventType(FederationEventType.FEDERATION_IDP_REGISTERED)
                .realm(realm)
                .idpId(idpId)
                .userId(adminUserId)
                .success(true)
                .details(Map.of(
                        "protocol", protocol,
                        "action", "create"
                ))
                .build();
    }
    
    /**
     * Create an IdP updated event
     */
    public static FederationEvent idpUpdated(String realm, String idpId, String adminUserId,
                                              Map<String, Object> changes) {
        return FederationEvent.builder()
                .eventType(FederationEventType.FEDERATION_IDP_UPDATED)
                .realm(realm)
                .idpId(idpId)
                .userId(adminUserId)
                .success(true)
                .details(Map.of(
                        "action", "update",
                        "changes", changes
                ))
                .build();
    }
    
    /**
     * Create an IdP deleted event
     */
    public static FederationEvent idpDeleted(String realm, String idpId, String adminUserId) {
        return FederationEvent.builder()
                .eventType(FederationEventType.FEDERATION_IDP_DELETED)
                .realm(realm)
                .idpId(idpId)
                .userId(adminUserId)
                .success(true)
                .details(Map.of(
                        "action", "delete"
                ))
                .build();
    }
}
