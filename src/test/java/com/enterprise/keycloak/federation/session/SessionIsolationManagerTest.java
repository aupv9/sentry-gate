package com.enterprise.keycloak.federation.session;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserSessionModel;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Tests for SessionIsolationManager.
 */
class SessionIsolationManagerTest {
    
    private UserSessionModel userSession;
    private UserModel user;
    private Map<String, String> sessionNotes;
    
    @BeforeEach
    void setUp() {
        sessionNotes = new HashMap<>();
        
        user = Mockito.mock(UserModel.class);
        when(user.getUsername()).thenReturn("test-user");
        
        userSession = Mockito.mock(UserSessionModel.class);
        when(userSession.getUser()).thenReturn(user);
        
        // Mock note storage
        doAnswer(invocation -> {
            String key = invocation.getArgument(0);
            String value = invocation.getArgument(1);
            sessionNotes.put(key, value);
            return null;
        }).when(userSession).setNote(anyString(), anyString());
        
        when(userSession.getNote(anyString())).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            return sessionNotes.get(key);
        });
        
        doAnswer(invocation -> {
            String key = invocation.getArgument(0);
            sessionNotes.remove(key);
            return null;
        }).when(userSession).removeNote(anyString());
    }
    
    @Test
    void shouldAddPartnerToUserSession() {
        // When
        SessionIsolationManager.addPartnerToUserSession(
                userSession, "acme-corp", "acme.com", "acme-idp");
        
        // Then
        assertThat(sessionNotes.get("federation.partnerId")).isEqualTo("acme-corp");
        assertThat(sessionNotes.get("federation.partnerDomain")).isEqualTo("acme.com");
        assertThat(sessionNotes.get("federation.partnerIdP")).isEqualTo("acme-idp");
        assertThat(sessionNotes.get("federation.isolationEnabled")).isEqualTo("true");
    }
    
    @Test
    void shouldGetPartnerFromSession() {
        // Given
        SessionIsolationManager.addPartnerToUserSession(
                userSession, "acme-corp", "acme.com", "acme-idp");
        
        // When
        String partnerId = SessionIsolationManager.getPartnerFromSession(userSession);
        
        // Then
        assertThat(partnerId).isEqualTo("acme-corp");
    }
    
    @Test
    void shouldCheckIsolationEnabled() {
        // Given
        SessionIsolationManager.addPartnerToUserSession(
                userSession, "acme-corp", "acme.com", "acme-idp");
        
        // When
        boolean enabled = SessionIsolationManager.isIsolationEnabled(userSession);
        
        // Then
        assertThat(enabled).isTrue();
    }
    
    @Test
    void shouldAllowAccessToOwnPartner() {
        // Given
        SessionIsolationManager.addPartnerToUserSession(
                userSession, "acme-corp", "acme.com", "acme-idp");
        
        // When
        SessionIsolationManager.SessionValidationResult result = 
                SessionIsolationManager.validateSessionAccess(userSession, "acme-corp");
        
        // Then
        assertThat(result.isAllowed()).isTrue();
        assertThat(result.getReason()).contains("validated");
    }
    
    @Test
    void shouldDenyCrossPartnerAccess() {
        // Given
        SessionIsolationManager.addPartnerToUserSession(
                userSession, "acme-corp", "acme.com", "acme-idp");
        
        // When
        SessionIsolationManager.SessionValidationResult result = 
                SessionIsolationManager.validateSessionAccess(userSession, "different-partner");
        
        // Then
        assertThat(result.isDenied()).isTrue();
        assertThat(result.getReason()).contains("Cross-partner access denied");
    }
    
    @Test
    void shouldAllowAccessWhenIsolationNotEnabled() {
        // Given: Session without isolation
        
        // When
        SessionIsolationManager.SessionValidationResult result = 
                SessionIsolationManager.validateSessionAccess(userSession, "any-partner");
        
        // Then
        assertThat(result.isAllowed()).isTrue();
        assertThat(result.getReason()).contains("not enabled");
    }
    
    @Test
    void shouldAllowAccessToOwnResources() {
        // Given
        SessionIsolationManager.addPartnerToUserSession(
                userSession, "acme-corp", "acme.com", "acme-idp");
        
        // When: No specific partner requested
        SessionIsolationManager.SessionValidationResult result = 
                SessionIsolationManager.validateSessionAccess(userSession, null);
        
        // Then
        assertThat(result.isAllowed()).isTrue();
        assertThat(result.getReason()).contains("own resources");
    }
    
    @Test
    void shouldGetPartnerClaims() {
        // Given
        SessionIsolationManager.addPartnerToUserSession(
                userSession, "acme-corp", "acme.com", "acme-idp");
        
        // When
        Map<String, Object> claims = SessionIsolationManager.getPartnerClaims(userSession);
        
        // Then
        assertThat(claims).containsEntry("partner_id", "acme-corp");
        assertThat(claims).containsEntry("partner_domain", "acme.com");
        assertThat(claims).containsEntry("partner_idp", "acme-idp");
        assertThat(claims).containsEntry("partner_isolation", true);
    }
    
    @Test
    void shouldReturnEmptyClaimsWhenNoPartner() {
        // When
        Map<String, Object> claims = SessionIsolationManager.getPartnerClaims(userSession);
        
        // Then
        assertThat(claims).isEmpty();
    }
    
    @Test
    void shouldRemovePartnerFromSession() {
        // Given
        SessionIsolationManager.addPartnerToUserSession(
                userSession, "acme-corp", "acme.com", "acme-idp");
        
        // When
        SessionIsolationManager.removePartnerFromSession(userSession);
        
        // Then
        assertThat(sessionNotes).doesNotContainKey("federation.partnerId");
        assertThat(sessionNotes).doesNotContainKey("federation.partnerDomain");
        assertThat(sessionNotes).doesNotContainKey("federation.partnerIdP");
        assertThat(sessionNotes).doesNotContainKey("federation.isolationEnabled");
    }
    
    @Test
    void shouldNotAddPartnerWhenIdIsNull() {
        // When
        SessionIsolationManager.addPartnerToUserSession(
                userSession, null, "acme.com", "acme-idp");
        
        // Then
        assertThat(sessionNotes).isEmpty();
    }
    
    @Test
    void shouldNotAddPartnerWhenIdIsEmpty() {
        // When
        SessionIsolationManager.addPartnerToUserSession(
                userSession, "", "acme.com", "acme-idp");
        
        // Then
        assertThat(sessionNotes).isEmpty();
    }
    
    @Test
    void shouldHandlePartialPartnerInformation() {
        // When: Only partner ID provided
        SessionIsolationManager.addPartnerToUserSession(
                userSession, "acme-corp", null, null);
        
        // Then
        assertThat(sessionNotes.get("federation.partnerId")).isEqualTo("acme-corp");
        assertThat(sessionNotes.get("federation.isolationEnabled")).isEqualTo("true");
        assertThat(sessionNotes).doesNotContainKey("federation.partnerDomain");
        assertThat(sessionNotes).doesNotContainKey("federation.partnerIdP");
    }
}
