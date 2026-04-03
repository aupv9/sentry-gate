package com.enterprise.keycloak.federation.audit;

import com.enterprise.keycloak.federation.model.entity.FederationAuditEventEntity;
import com.enterprise.keycloak.federation.model.repository.FederationAuditEventRepository;
import jakarta.persistence.EntityManager;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Service for logging configuration changes to audit log
 */
public class ConfigurationAuditLogger {
    
    private static final Logger logger = LoggerFactory.getLogger(ConfigurationAuditLogger.class);
    
    private final KeycloakSession session;
    private final EntityManager entityManager;
    
    public ConfigurationAuditLogger(KeycloakSession session, EntityManager entityManager) {
        this.session = session;
        this.entityManager = entityManager;
    }
    
    /**
     * Log IdP configuration creation
     */
    public void logIdPCreated(RealmModel realm, String idpId, String displayName, 
                              String protocol, String adminUserId, String adminUsername) {
        Map<String, Object> details = new HashMap<>();
        details.put("action", "CREATE");
        details.put("idpId", idpId);
        details.put("displayName", displayName);
        details.put("protocol", protocol);
        details.put("adminUserId", adminUserId);
        details.put("adminUsername", adminUsername);
        
        logConfigurationChange(realm, "FEDERATION_IDP_CREATED", idpId, adminUserId, details);
    }
    
    /**
     * Log IdP configuration update
     */
    public void logIdPUpdated(RealmModel realm, String idpId, String displayName,
                              Map<String, Object> changes, String adminUserId, String adminUsername) {
        Map<String, Object> details = new HashMap<>();
        details.put("action", "UPDATE");
        details.put("idpId", idpId);
        details.put("displayName", displayName);
        details.put("changes", changes);
        details.put("adminUserId", adminUserId);
        details.put("adminUsername", adminUsername);
        
        logConfigurationChange(realm, "FEDERATION_IDP_UPDATED", idpId, adminUserId, details);
    }
    
    /**
     * Log IdP configuration deletion
     */
    public void logIdPDeleted(RealmModel realm, String idpId, String displayName,
                              String adminUserId, String adminUsername) {
        Map<String, Object> details = new HashMap<>();
        details.put("action", "DELETE");
        details.put("idpId", idpId);
        details.put("displayName", displayName);
        details.put("adminUserId", adminUserId);
        details.put("adminUsername", adminUsername);
        
        logConfigurationChange(realm, "FEDERATION_IDP_DELETED", idpId, adminUserId, details);
    }
    
    /**
     * Log routing rule creation
     */
    public void logRuleCreated(RealmModel realm, String ruleId, int priority,
                               String targetIdpId, String adminUserId, String adminUsername) {
        Map<String, Object> details = new HashMap<>();
        details.put("action", "CREATE");
        details.put("ruleId", ruleId);
        details.put("priority", priority);
        details.put("targetIdpId", targetIdpId);
        details.put("adminUserId", adminUserId);
        details.put("adminUsername", adminUsername);
        
        logConfigurationChange(realm, "FEDERATION_RULE_CREATED", ruleId, adminUserId, details);
    }
    
    /**
     * Log routing rule update
     */
    public void logRuleUpdated(RealmModel realm, String ruleId, Map<String, Object> changes,
                               String adminUserId, String adminUsername) {
        Map<String, Object> details = new HashMap<>();
        details.put("action", "UPDATE");
        details.put("ruleId", ruleId);
        details.put("changes", changes);
        details.put("adminUserId", adminUserId);
        details.put("adminUsername", adminUsername);
        
        logConfigurationChange(realm, "FEDERATION_RULE_UPDATED", ruleId, adminUserId, details);
    }
    
    /**
     * Log routing rule deletion
     */
    public void logRuleDeleted(RealmModel realm, String ruleId, String adminUserId, String adminUsername) {
        Map<String, Object> details = new HashMap<>();
        details.put("action", "DELETE");
        details.put("ruleId", ruleId);
        details.put("adminUserId", adminUserId);
        details.put("adminUsername", adminUsername);
        
        logConfigurationChange(realm, "FEDERATION_RULE_DELETED", ruleId, adminUserId, details);
    }
    
    /**
     * Log enrichment configuration change
     */
    public void logEnrichmentConfigChanged(RealmModel realm, String enricherId, String action,
                                           String adminUserId, String adminUsername) {
        Map<String, Object> details = new HashMap<>();
        details.put("action", action);
        details.put("enricherId", enricherId);
        details.put("adminUserId", adminUserId);
        details.put("adminUsername", adminUsername);
        
        logConfigurationChange(realm, "FEDERATION_ENRICHMENT_CONFIG_CHANGED", enricherId, adminUserId, details);
    }
    
    /**
     * Log certificate change for SAML IdP
     */
    public void logCertificateChanged(RealmModel realm, String idpId, String action,
                                      String certificateAlias, String adminUserId, String adminUsername) {
        Map<String, Object> details = new HashMap<>();
        details.put("action", action);
        details.put("idpId", idpId);
        details.put("certificateAlias", certificateAlias);
        details.put("adminUserId", adminUserId);
        details.put("adminUsername", adminUsername);
        
        logConfigurationChange(realm, "FEDERATION_CERTIFICATE_CHANGED", idpId, adminUserId, details);
    }
    
    /**
     * Core method to log configuration changes
     */
    private void logConfigurationChange(RealmModel realm, String eventType, String resourceId,
                                       String adminUserId, Map<String, Object> details) {
        try {
            // Create audit event entity
            FederationAuditEventEntity auditEvent = new FederationAuditEventEntity();
            auditEvent.setId(UUID.randomUUID().toString());
            auditEvent.setEventType(eventType);
            auditEvent.setRealmId(realm.getId());
            auditEvent.setUserId(adminUserId);
            auditEvent.setIdpId(resourceId);
            auditEvent.setTimestamp(Instant.now());
            auditEvent.setDetails(details);
            
            // Generate correlation ID for tracing
            String correlationId = CorrelationIdGenerator.generate();
            auditEvent.setCorrelationId(correlationId);
            
            // Save to database
            FederationAuditEventRepository repository = new FederationAuditEventRepository(entityManager);
            repository.save(auditEvent);
            
            // Stream to external systems
            streamAuditEvent(auditEvent);
            
            logger.info("Configuration change logged: eventType={}, resourceId={}, adminUserId={}, correlationId={}",
                    eventType, resourceId, adminUserId, correlationId);
            
        } catch (Exception e) {
            logger.error("Failed to log configuration change: eventType={}, resourceId={}",
                    eventType, resourceId, e);
        }
    }
    
    /**
     * Stream audit event to external systems (Kafka, etc.)
     */
    private void streamAuditEvent(FederationAuditEventEntity auditEventEntity) {
        try {
            AuditStreamerProvider streamer = session.getProvider(AuditStreamerProvider.class);
            if (streamer != null) {
                // Convert entity to event
                FederationEvent event = FederationEvent.builder()
                        .eventId(auditEventEntity.getId())
                        .eventType(FederationEventType.valueOf(auditEventEntity.getEventType()))
                        .timestamp(auditEventEntity.getTimestamp())
                        .realm(auditEventEntity.getRealmId())
                        .userId(auditEventEntity.getUserId())
                        .clientId(auditEventEntity.getClientId())
                        .idpId(auditEventEntity.getIdpId())
                        .ipAddress(auditEventEntity.getIpAddress())
                        .correlationId(auditEventEntity.getCorrelationId())
                        .details(auditEventEntity.getDetails())
                        .build();
                
                streamer.streamEventAsync(event);
            }
        } catch (Exception e) {
            logger.warn("Failed to stream audit event to external systems: {}", auditEventEntity.getId(), e);
        }
    }
    
    /**
     * Get admin user information from session
     */
    public static AdminInfo getAdminInfo(KeycloakSession session) {
        try {
            UserModel user = session.getContext().getAuthenticationSession() != null
                    ? session.getContext().getAuthenticationSession().getAuthenticatedUser()
                    : null;
            
            if (user == null && session.getContext().getClient() != null) {
                // Try to get from token if available
                user = session.users().getUserById(session.getContext().getRealm(), 
                        session.getContext().getClient().getClientId());
            }
            
            if (user != null) {
                return new AdminInfo(user.getId(), user.getUsername());
            }
            
            return new AdminInfo("system", "system");
            
        } catch (Exception e) {
            logger.debug("Could not determine admin user", e);
            return new AdminInfo("unknown", "unknown");
        }
    }
    
    /**
     * Admin information holder
     */
    public static class AdminInfo {
        private final String userId;
        private final String username;
        
        public AdminInfo(String userId, String username) {
            this.userId = userId;
            this.username = username;
        }
        
        public String getUserId() {
            return userId;
        }
        
        public String getUsername() {
            return username;
        }
    }
}
