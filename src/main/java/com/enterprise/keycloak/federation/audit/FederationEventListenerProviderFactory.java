package com.enterprise.keycloak.federation.audit;

import org.keycloak.Config;
import org.keycloak.events.EventListenerProvider;
import org.keycloak.events.EventListenerProviderFactory;
import org.keycloak.events.EventType;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.Set;

/**
 * Factory for creating FederationEventListener instances
 */
public class FederationEventListenerProviderFactory implements EventListenerProviderFactory {
    
    private static final Logger logger = LoggerFactory.getLogger(FederationEventListenerProviderFactory.class);
    private static final String PROVIDER_ID = "federation-audit";
    
    private Set<EventType> includedEvents;
    private double samplingRate;
    private String auditStreamerProviderId;
    
    @Override
    public EventListenerProvider create(KeycloakSession session) {
        // Get audit streamer provider
        AuditStreamerProvider auditStreamer = session.getProvider(
                AuditStreamerProvider.class, 
                auditStreamerProviderId
        );
        
        if (auditStreamer == null) {
            logger.warn("Audit streamer provider not found: {}, using logging provider", 
                    auditStreamerProviderId);
            auditStreamer = session.getProvider(AuditStreamerProvider.class, "logging");
        }
        
        return new FederationEventListener(session, auditStreamer, includedEvents, samplingRate);
    }
    
    @Override
    public void init(Config.Scope config) {
        // Configure which events to capture
        String eventsConfig = config.get("includedEvents", "");
        includedEvents = new HashSet<>();
        
        if (!eventsConfig.isEmpty()) {
            String[] eventNames = eventsConfig.split(",");
            for (String eventName : eventNames) {
                try {
                    EventType eventType = EventType.valueOf(eventName.trim().toUpperCase());
                    includedEvents.add(eventType);
                } catch (IllegalArgumentException e) {
                    logger.warn("Unknown event type: {}", eventName);
                }
            }
        } else {
            // Default: capture all authentication-related events
            includedEvents.add(EventType.LOGIN);
            includedEvents.add(EventType.LOGIN_ERROR);
            includedEvents.add(EventType.LOGOUT);
            includedEvents.add(EventType.IDENTITY_PROVIDER_FIRST_LOGIN);
            includedEvents.add(EventType.IDENTITY_PROVIDER_POST_LOGIN);
            includedEvents.add(EventType.IDENTITY_PROVIDER_LOGIN_ERROR);
        }
        
        // Configure sampling rate (0.0 to 1.0)
        String samplingRateStr = config.get("samplingRate", "1.0");
        try {
            samplingRate = Double.parseDouble(samplingRateStr);
        } catch (NumberFormatException e) {
            logger.warn("Invalid sampling rate: {}, using 1.0", samplingRateStr);
            samplingRate = 1.0;
        }
        if (samplingRate < 0.0 || samplingRate > 1.0) {
            logger.warn("Invalid sampling rate: {}, using 1.0", samplingRate);
            samplingRate = 1.0;
        }
        
        // Configure audit streamer provider to use
        auditStreamerProviderId = config.get("auditStreamerProvider", "logging");
        
        logger.info("Federation event listener initialized: includedEvents={}, samplingRate={}, auditStreamer={}", 
                includedEvents.size(), samplingRate, auditStreamerProviderId);
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // No post-initialization needed
    }
    
    @Override
    public void close() {
        // Cleanup handled by provider instances
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
