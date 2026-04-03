package com.enterprise.keycloak.federation.audit;

import com.enterprise.keycloak.federation.model.entity.FederationAuditEventEntity;
import com.enterprise.keycloak.federation.model.repository.FederationAuditEventRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.mockito.ArgumentCaptor;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ConfigurationAuditLogger
 */
class ConfigurationAuditLoggerTest {
    
    private KeycloakSession session;
    private EntityManager entityManager;
    private RealmModel realm;
    private ConfigurationAuditLogger auditLogger;
    private AuditStreamerProvider streamerProvider;
    
    @BeforeEach
    void setUp() {
        session = mock(KeycloakSession.class);
        entityManager = mock(EntityManager.class);
        realm = mock(RealmModel.class);
        streamerProvider = mock(AuditStreamerProvider.class);
        
        when(realm.getId()).thenReturn("test-realm");
        when(session.getProvider(AuditStreamerProvider.class)).thenReturn(streamerProvider);
        
        auditLogger = new ConfigurationAuditLogger(session, entityManager);
    }
    
    @Test
    void shouldLogIdPCreated() {
        // Given
        String idpId = "azure-ad";
        String displayName = "Azure AD";
        String protocol = "OIDC";
        String adminUserId = "admin-123";
        String adminUsername = "admin";
        
        // When
        auditLogger.logIdPCreated(realm, idpId, displayName, protocol, adminUserId, adminUsername);
        
        // Then
        ArgumentCaptor<FederationAuditEventEntity> captor = ArgumentCaptor.forClass(FederationAuditEventEntity.class);
        verify(entityManager).persist(captor.capture());
        
        FederationAuditEventEntity entity = captor.getValue();
        assertThat(entity.getEventType()).isEqualTo("FEDERATION_IDP_CREATED");
        assertThat(entity.getRealmId()).isEqualTo("test-realm");
        assertThat(entity.getUserId()).isEqualTo(adminUserId);
        assertThat(entity.getIdpId()).isEqualTo(idpId);
        assertThat(entity.getDetails()).containsEntry("action", "CREATE");
        assertThat(entity.getDetails()).containsEntry("idpId", idpId);
        assertThat(entity.getDetails()).containsEntry("displayName", displayName);
        assertThat(entity.getDetails()).containsEntry("protocol", protocol);
        assertThat(entity.getDetails()).containsEntry("adminUserId", adminUserId);
        assertThat(entity.getDetails()).containsEntry("adminUsername", adminUsername);
        assertThat(entity.getCorrelationId()).isNotNull();
        assertThat(entity.getTimestamp()).isNotNull();
    }
    
    @Test
    void shouldLogIdPUpdated() {
        // Given
        String idpId = "azure-ad";
        String displayName = "Azure AD Updated";
        Map<String, Object> changes = new HashMap<>();
        changes.put("displayName", "Azure AD Updated");
        changes.put("enabled", true);
        String adminUserId = "admin-123";
        String adminUsername = "admin";
        
        // When
        auditLogger.logIdPUpdated(realm, idpId, displayName, changes, adminUserId, adminUsername);
        
        // Then
        ArgumentCaptor<FederationAuditEventEntity> captor = ArgumentCaptor.forClass(FederationAuditEventEntity.class);
        verify(entityManager).persist(captor.capture());
        
        FederationAuditEventEntity entity = captor.getValue();
        assertThat(entity.getEventType()).isEqualTo("FEDERATION_IDP_UPDATED");
        assertThat(entity.getRealmId()).isEqualTo("test-realm");
        assertThat(entity.getUserId()).isEqualTo(adminUserId);
        assertThat(entity.getIdpId()).isEqualTo(idpId);
        assertThat(entity.getDetails()).containsEntry("action", "UPDATE");
        assertThat(entity.getDetails()).containsEntry("changes", changes);
    }
    
    @Test
    void shouldLogIdPDeleted() {
        // Given
        String idpId = "azure-ad";
        String displayName = "Azure AD";
        String adminUserId = "admin-123";
        String adminUsername = "admin";
        
        // When
        auditLogger.logIdPDeleted(realm, idpId, displayName, adminUserId, adminUsername);
        
        // Then
        ArgumentCaptor<FederationAuditEventEntity> captor = ArgumentCaptor.forClass(FederationAuditEventEntity.class);
        verify(entityManager).persist(captor.capture());
        
        FederationAuditEventEntity entity = captor.getValue();
        assertThat(entity.getEventType()).isEqualTo("FEDERATION_IDP_DELETED");
        assertThat(entity.getRealmId()).isEqualTo("test-realm");
        assertThat(entity.getUserId()).isEqualTo(adminUserId);
        assertThat(entity.getIdpId()).isEqualTo(idpId);
        assertThat(entity.getDetails()).containsEntry("action", "DELETE");
    }
    
    @Test
    void shouldLogRuleCreated() {
        // Given
        String ruleId = "rule-123";
        int priority = 100;
        String targetIdpId = "azure-ad";
        String adminUserId = "admin-123";
        String adminUsername = "admin";
        
        // When
        auditLogger.logRuleCreated(realm, ruleId, priority, targetIdpId, adminUserId, adminUsername);
        
        // Then
        ArgumentCaptor<FederationAuditEventEntity> captor = ArgumentCaptor.forClass(FederationAuditEventEntity.class);
        verify(entityManager).persist(captor.capture());
        
        FederationAuditEventEntity entity = captor.getValue();
        assertThat(entity.getEventType()).isEqualTo("FEDERATION_RULE_CREATED");
        assertThat(entity.getRealmId()).isEqualTo("test-realm");
        assertThat(entity.getUserId()).isEqualTo(adminUserId);
        assertThat(entity.getIdpId()).isEqualTo(ruleId);
        assertThat(entity.getDetails()).containsEntry("action", "CREATE");
        assertThat(entity.getDetails()).containsEntry("ruleId", ruleId);
        assertThat(entity.getDetails()).containsEntry("priority", priority);
        assertThat(entity.getDetails()).containsEntry("targetIdpId", targetIdpId);
    }
    
    @Test
    void shouldLogRuleUpdated() {
        // Given
        String ruleId = "rule-123";
        Map<String, Object> changes = new HashMap<>();
        changes.put("priority", 200);
        changes.put("enabled", false);
        String adminUserId = "admin-123";
        String adminUsername = "admin";
        
        // When
        auditLogger.logRuleUpdated(realm, ruleId, changes, adminUserId, adminUsername);
        
        // Then
        ArgumentCaptor<FederationAuditEventEntity> captor = ArgumentCaptor.forClass(FederationAuditEventEntity.class);
        verify(entityManager).persist(captor.capture());
        
        FederationAuditEventEntity entity = captor.getValue();
        assertThat(entity.getEventType()).isEqualTo("FEDERATION_RULE_UPDATED");
        assertThat(entity.getRealmId()).isEqualTo("test-realm");
        assertThat(entity.getUserId()).isEqualTo(adminUserId);
        assertThat(entity.getIdpId()).isEqualTo(ruleId);
        assertThat(entity.getDetails()).containsEntry("action", "UPDATE");
        assertThat(entity.getDetails()).containsEntry("changes", changes);
    }
    
    @Test
    void shouldLogRuleDeleted() {
        // Given
        String ruleId = "rule-123";
        String adminUserId = "admin-123";
        String adminUsername = "admin";
        
        // When
        auditLogger.logRuleDeleted(realm, ruleId, adminUserId, adminUsername);
        
        // Then
        ArgumentCaptor<FederationAuditEventEntity> captor = ArgumentCaptor.forClass(FederationAuditEventEntity.class);
        verify(entityManager).persist(captor.capture());
        
        FederationAuditEventEntity entity = captor.getValue();
        assertThat(entity.getEventType()).isEqualTo("FEDERATION_RULE_DELETED");
        assertThat(entity.getRealmId()).isEqualTo("test-realm");
        assertThat(entity.getUserId()).isEqualTo(adminUserId);
        assertThat(entity.getIdpId()).isEqualTo(ruleId);
        assertThat(entity.getDetails()).containsEntry("action", "DELETE");
    }
    
    @Test
    void shouldLogEnrichmentConfigChanged() {
        // Given
        String enricherId = "enricher-123";
        String action = "UPDATE";
        String adminUserId = "admin-123";
        String adminUsername = "admin";
        
        // When
        auditLogger.logEnrichmentConfigChanged(realm, enricherId, action, adminUserId, adminUsername);
        
        // Then
        ArgumentCaptor<FederationAuditEventEntity> captor = ArgumentCaptor.forClass(FederationAuditEventEntity.class);
        verify(entityManager).persist(captor.capture());
        
        FederationAuditEventEntity entity = captor.getValue();
        assertThat(entity.getEventType()).isEqualTo("FEDERATION_ENRICHMENT_CONFIG_CHANGED");
        assertThat(entity.getRealmId()).isEqualTo("test-realm");
        assertThat(entity.getUserId()).isEqualTo(adminUserId);
        assertThat(entity.getIdpId()).isEqualTo(enricherId);
        assertThat(entity.getDetails()).containsEntry("action", action);
    }
    
    @Test
    void shouldLogCertificateChanged() {
        // Given
        String idpId = "saml-idp";
        String action = "ADD";
        String certificateAlias = "cert-2025";
        String adminUserId = "admin-123";
        String adminUsername = "admin";
        
        // When
        auditLogger.logCertificateChanged(realm, idpId, action, certificateAlias, adminUserId, adminUsername);
        
        // Then
        ArgumentCaptor<FederationAuditEventEntity> captor = ArgumentCaptor.forClass(FederationAuditEventEntity.class);
        verify(entityManager).persist(captor.capture());
        
        FederationAuditEventEntity entity = captor.getValue();
        assertThat(entity.getEventType()).isEqualTo("FEDERATION_CERTIFICATE_CHANGED");
        assertThat(entity.getRealmId()).isEqualTo("test-realm");
        assertThat(entity.getUserId()).isEqualTo(adminUserId);
        assertThat(entity.getIdpId()).isEqualTo(idpId);
        assertThat(entity.getDetails()).containsEntry("action", action);
        assertThat(entity.getDetails()).containsEntry("certificateAlias", certificateAlias);
    }
    
    @Test
    void shouldStreamEventToExternalSystems() {
        // Given
        String idpId = "azure-ad";
        String displayName = "Azure AD";
        String protocol = "OIDC";
        String adminUserId = "admin-123";
        String adminUsername = "admin";
        
        // When
        auditLogger.logIdPCreated(realm, idpId, displayName, protocol, adminUserId, adminUsername);
        
        // Then
        verify(streamerProvider).streamEventAsync(any(FederationEvent.class));
    }
    
    @Test
    void shouldHandleStreamingFailureGracefully() {
        // Given
        when(streamerProvider.streamEventAsync(any())).thenThrow(new RuntimeException("Kafka unavailable"));
        
        String idpId = "azure-ad";
        String displayName = "Azure AD";
        String protocol = "OIDC";
        String adminUserId = "admin-123";
        String adminUsername = "admin";
        
        // When - should not throw exception
        auditLogger.logIdPCreated(realm, idpId, displayName, protocol, adminUserId, adminUsername);
        
        // Then - event should still be persisted to database
        verify(entityManager).persist(any(FederationAuditEventEntity.class));
    }
    
    @Test
    void shouldGenerateUniqueCorrelationIds() {
        // Given
        String idpId = "azure-ad";
        String displayName = "Azure AD";
        String protocol = "OIDC";
        String adminUserId = "admin-123";
        String adminUsername = "admin";
        
        // When
        auditLogger.logIdPCreated(realm, idpId, displayName, protocol, adminUserId, adminUsername);
        auditLogger.logIdPCreated(realm, "google", "Google", "OIDC", adminUserId, adminUsername);
        
        // Then
        ArgumentCaptor<FederationAuditEventEntity> captor = ArgumentCaptor.forClass(FederationAuditEventEntity.class);
        verify(entityManager, times(2)).persist(captor.capture());
        
        String correlationId1 = captor.getAllValues().get(0).getCorrelationId();
        String correlationId2 = captor.getAllValues().get(1).getCorrelationId();
        
        assertThat(correlationId1).isNotNull();
        assertThat(correlationId2).isNotNull();
        assertThat(correlationId1).isNotEqualTo(correlationId2);
    }
}
