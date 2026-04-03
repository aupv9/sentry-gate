package com.enterprise.keycloak.federation.audit;

import org.keycloak.events.Event;
import org.keycloak.events.EventListenerProvider;
import org.keycloak.events.EventType;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.models.KeycloakSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Set;

/**
 * Keycloak EventListener integration for federation events
 * 
 * Hooks into Keycloak's event system to capture authentication events
 * and emit federation-specific audit events.
 * 
 * Features:
 * - Captures LOGIN, LOGIN_ERROR, LOGOUT events
 * - Extracts federation context from event details
 * - Supports event filtering and sampling
 * - Integrates with AuditStreamerProvider
 */
public class FederationEventListener implements EventListenerProvider {
    
    private static final Logger logger = LoggerFactory.getLogger(FederationEventListener.class);
    
    private final KeycloakSession session;
    private final AuditStreamerProvider auditStreamer;
    private final Set<EventType> includedEvents;
    private final double samplingRate;
    
    public FederationEventListener(KeycloakSession session, AuditStreamerProvider auditStreamer,
                                    Set<EventType> includedEvents, double samplingRate) {
        this.session = session;
        this.auditStreamer = auditStreamer;
        this.includedEvents = includedEvents;
        this.samplingRate = samplingRate;
    }
    
    @Override
    public void onEvent(Event event) {
        // Check if event type should be processed
        if (!includedEvents.isEmpty() && !includedEvents.contains(event.getType())) {
            return;
        }
        
        // Apply sampling
        if (samplingRate < 1.0 && Math.random() > samplingRate) {
            return;
        }
        
        try {
            FederationEvent federationEvent = convertToFederationEvent(event);
            if (federationEvent != null) {
                auditStreamer.streamEventAsync(federationEvent);
            }
        } catch (Exception e) {
            logger.error("Failed to process event: {}", event.getType(), e);
        }
    }
    
    @Override
    public void onEvent(AdminEvent event, boolean includeRepresentation) {
        // Check if this is a federation-related admin event
        if (!isFederationAdminEvent(event)) {
            return;
        }
        
        try {
            FederationEvent federationEvent = convertAdminEvent(event);
            if (federationEvent != null) {
                auditStreamer.streamEventAsync(federationEvent);
            }
        } catch (Exception e) {
            logger.error("Failed to process admin event: {}", event.getOperationType(), e);
        }
    }
    
    @Override
    public void close() {
        // Cleanup handled by audit streamer
    }
    
    /**
     * Convert Keycloak Event to FederationEvent
     */
    private FederationEvent convertToFederationEvent(Event event) {
        Map<String, String> details = event.getDetails();
        
        // Extract federation-specific details
        String idpId = details != null ? details.get("identity_provider") : null;
        String emailDomain = extractEmailDomain(event.getUserId(), details);
        
        // Only create federation event if it involves an IdP
        if (idpId == null) {
            return null;
        }
        
        switch (event.getType()) {
            case LOGIN:
                return FederationEvent.authSuccess(
                        event.getRealmId(),
                        event.getUserId(),
                        event.getClientId(),
                        idpId,
                        event.getIpAddress(),
                        CorrelationIdGenerator.get(),
                        0L // Duration not available from event
                );
                
            case LOGIN_ERROR:
                return FederationEvent.authFailure(
                        event.getRealmId(),
                        event.getUserId(),
                        event.getClientId(),
                        idpId,
                        event.getIpAddress(),
                        CorrelationIdGenerator.get(),
                        event.getError(),
                        event.getError()
                );
                
            case IDENTITY_PROVIDER_FIRST_LOGIN:
            case IDENTITY_PROVIDER_POST_LOGIN:
                // These are federation-specific events
                return FederationEvent.builder()
                        .eventType(FederationEventType.FEDERATION_AUTH_SUCCESS)
                        .realm(event.getRealmId())
                        .userId(event.getUserId())
                        .clientId(event.getClientId())
                        .idpId(idpId)
                        .ipAddress(event.getIpAddress())
                        .emailDomain(emailDomain)
                        .correlationId(CorrelationIdGenerator.get())
                        .success(true)
                        .details(details != null ? Map.copyOf(details) : null)
                        .build();
                
            default:
                return null;
        }
    }
    
    /**
     * Convert AdminEvent to FederationEvent
     */
    private FederationEvent convertAdminEvent(AdminEvent event) {
        String resourcePath = event.getResourcePath();
        
        // Check if this is an IdP or routing rule change
        if (resourcePath.contains("identity-provider") || 
            resourcePath.contains("federation-hub")) {
            
            String idpId = extractIdpIdFromPath(resourcePath);
            
            switch (event.getOperationType()) {
                case CREATE:
                    return FederationEvent.idpRegistered(
                            event.getRealmId(),
                            idpId,
                            "unknown", // Protocol not available in admin event
                            event.getAuthDetails() != null ? event.getAuthDetails().getUserId() : null
                    );
                    
                case UPDATE:
                    return FederationEvent.idpUpdated(
                            event.getRealmId(),
                            idpId,
                            event.getAuthDetails() != null ? event.getAuthDetails().getUserId() : null,
                            Map.of("resourcePath", resourcePath)
                    );
                    
                case DELETE:
                    return FederationEvent.idpDeleted(
                            event.getRealmId(),
                            idpId,
                            event.getAuthDetails() != null ? event.getAuthDetails().getUserId() : null
                    );
                    
                default:
                    return null;
            }
        }
        
        return null;
    }
    
    /**
     * Check if admin event is federation-related
     */
    private boolean isFederationAdminEvent(AdminEvent event) {
        String resourcePath = event.getResourcePath();
        return resourcePath != null && 
               (resourcePath.contains("identity-provider") || 
                resourcePath.contains("federation-hub"));
    }
    
    /**
     * Extract email domain from user details
     */
    private String extractEmailDomain(String userId, Map<String, String> details) {
        if (details == null) {
            return null;
        }
        
        String email = details.get("email");
        if (email != null && email.contains("@")) {
            return email.substring(email.indexOf("@") + 1).toLowerCase();
        }
        
        String username = details.get("username");
        if (username != null && username.contains("@")) {
            return username.substring(username.indexOf("@") + 1).toLowerCase();
        }
        
        return null;
    }
    
    /**
     * Extract IdP ID from resource path
     */
    private String extractIdpIdFromPath(String resourcePath) {
        if (resourcePath == null) {
            return "unknown";
        }
        
        // Extract from paths like: "identity-provider/instances/azure-ad"
        String[] parts = resourcePath.split("/");
        if (parts.length > 0) {
            return parts[parts.length - 1];
        }
        
        return "unknown";
    }
}
