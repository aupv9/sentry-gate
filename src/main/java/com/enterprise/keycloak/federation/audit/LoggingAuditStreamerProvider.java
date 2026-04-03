package com.enterprise.keycloak.federation.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.keycloak.models.KeycloakSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Simple audit streamer that logs events to SLF4J
 * 
 * Useful for development and testing, or as a fallback when other
 * streaming targets are unavailable.
 */
public class LoggingAuditStreamerProvider extends BufferedAuditStreamerProvider {
    
    private static final Logger logger = LoggerFactory.getLogger("FEDERATION_AUDIT");
    private final ObjectMapper objectMapper;
    
    public LoggingAuditStreamerProvider(KeycloakSession session) {
        super();
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.objectMapper.enable(SerializationFeature.INDENT_OUTPUT);
    }
    
    @Override
    protected void sendEvent(FederationEvent event) throws Exception {
        String json = objectMapper.writeValueAsString(event);
        logger.info("Federation Event: {}", json);
    }
}
