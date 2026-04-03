package com.enterprise.keycloak.federation.registry;

import org.junit.jupiter.api.Test;
import org.keycloak.models.RealmModel;
import org.mockito.Mockito;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Tests for CallbackUrlGenerator.
 */
class CallbackUrlGeneratorTest {
    
    @Test
    void shouldGenerateOidcRedirectUri() {
        // Given
        String baseUrl = "https://keycloak.example.com";
        RealmModel realm = Mockito.mock(RealmModel.class);
        when(realm.getName()).thenReturn("test-realm");
        String idpId = "partner-idp";
        
        // When
        String redirectUri = CallbackUrlGenerator.generateOidcRedirectUri(baseUrl, realm, idpId);
        
        // Then
        assertThat(redirectUri).isEqualTo(
                "https://keycloak.example.com/auth/realms/test-realm/broker/partner-idp/endpoint");
    }
    
    @Test
    void shouldGenerateSamlAcsUrl() {
        // Given
        String baseUrl = "https://keycloak.example.com";
        RealmModel realm = Mockito.mock(RealmModel.class);
        when(realm.getName()).thenReturn("test-realm");
        String idpId = "partner-saml-idp";
        
        // When
        String acsUrl = CallbackUrlGenerator.generateSamlAcsUrl(baseUrl, realm, idpId);
        
        // Then
        assertThat(acsUrl).startsWith(
                "https://keycloak.example.com/auth/realms/test-realm/broker/partner-saml-idp/endpoint/clients/");
        assertThat(acsUrl).contains("partner-saml-idp-client");
    }
    
    @Test
    void shouldHandleTrailingSlashInBaseUrl() {
        // Given
        String baseUrl = "https://keycloak.example.com/";
        RealmModel realm = Mockito.mock(RealmModel.class);
        when(realm.getName()).thenReturn("test-realm");
        String idpId = "partner-idp";
        
        // When
        String redirectUri = CallbackUrlGenerator.generateOidcRedirectUri(baseUrl, realm, idpId);
        
        // Then
        assertThat(redirectUri).isEqualTo(
                "https://keycloak.example.com/auth/realms/test-realm/broker/partner-idp/endpoint");
        assertThat(redirectUri).doesNotContain("//auth");
    }
    
    @Test
    void shouldEncodeSpecialCharactersInRealmName() {
        // Given
        String baseUrl = "https://keycloak.example.com";
        RealmModel realm = Mockito.mock(RealmModel.class);
        when(realm.getName()).thenReturn("test realm with spaces");
        String idpId = "partner-idp";
        
        // When
        String redirectUri = CallbackUrlGenerator.generateOidcRedirectUri(baseUrl, realm, idpId);
        
        // Then
        assertThat(redirectUri).contains("test%20realm%20with%20spaces");
    }
    
    @Test
    void shouldEncodeSpecialCharactersInIdpId() {
        // Given
        String baseUrl = "https://keycloak.example.com";
        RealmModel realm = Mockito.mock(RealmModel.class);
        when(realm.getName()).thenReturn("test-realm");
        String idpId = "partner-idp@special";
        
        // When
        String redirectUri = CallbackUrlGenerator.generateOidcRedirectUri(baseUrl, realm, idpId);
        
        // Then
        assertThat(redirectUri).contains("partner-idp%40special");
    }
    
    @Test
    void shouldValidateCallbackUrl() throws ValidationException {
        // Given
        String validUrl = "https://keycloak.example.com/auth/realms/test/broker/idp/endpoint";
        
        // When/Then
        assertThat(CallbackUrlGenerator.validateCallbackUrl(validUrl)).isTrue();
    }
    
    @Test
    void shouldRejectEmptyCallbackUrl() {
        // Given
        String emptyUrl = "";
        
        // When/Then
        assertThatThrownBy(() -> CallbackUrlGenerator.validateCallbackUrl(emptyUrl))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot be empty");
    }
    
    @Test
    void shouldRejectInvalidProtocol() {
        // Given
        String invalidUrl = "ftp://keycloak.example.com/callback";
        
        // When/Then
        assertThatThrownBy(() -> CallbackUrlGenerator.validateCallbackUrl(invalidUrl))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("HTTP or HTTPS");
    }
    
    @Test
    void shouldRejectMaliciousContent() {
        // Given
        String maliciousUrl = "https://keycloak.example.com/callback?redirect=javascript:alert(1)";
        
        // When/Then
        assertThatThrownBy(() -> CallbackUrlGenerator.validateCallbackUrl(maliciousUrl))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("malicious");
    }
    
    @Test
    void shouldRejectTooLongUrl() {
        // Given
        String longUrl = "https://keycloak.example.com/" + "a".repeat(1020);
        
        // When/Then
        assertThatThrownBy(() -> CallbackUrlGenerator.validateCallbackUrl(longUrl))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("maximum length");
    }
    
    @Test
    void shouldValidateCallbackUrlOnResponse() throws ValidationException {
        // Given
        String expectedUrl = "https://keycloak.example.com/auth/realms/test/broker/idp/endpoint";
        String actualUrl = "https://keycloak.example.com/auth/realms/test/broker/idp/endpoint";
        
        // When/Then
        assertThat(CallbackUrlGenerator.validateCallbackUrlOnResponse(expectedUrl, actualUrl)).isTrue();
    }
    
    @Test
    void shouldValidateCallbackUrlWithTrailingSlash() throws ValidationException {
        // Given
        String expectedUrl = "https://keycloak.example.com/auth/realms/test/broker/idp/endpoint";
        String actualUrl = "https://keycloak.example.com/auth/realms/test/broker/idp/endpoint/";
        
        // When/Then - should normalize and match
        assertThat(CallbackUrlGenerator.validateCallbackUrlOnResponse(expectedUrl, actualUrl)).isTrue();
    }
    
    @Test
    void shouldValidateCallbackUrlWithQueryParameters() throws ValidationException {
        // Given
        String expectedUrl = "https://keycloak.example.com/auth/realms/test/broker/idp/endpoint";
        String actualUrl = "https://keycloak.example.com/auth/realms/test/broker/idp/endpoint?state=xyz";
        
        // When/Then - should normalize and match (query params ignored)
        assertThat(CallbackUrlGenerator.validateCallbackUrlOnResponse(expectedUrl, actualUrl)).isTrue();
    }
    
    @Test
    void shouldRejectMismatchedCallbackUrl() {
        // Given
        String expectedUrl = "https://keycloak.example.com/auth/realms/test/broker/idp1/endpoint";
        String actualUrl = "https://keycloak.example.com/auth/realms/test/broker/idp2/endpoint";
        
        // When/Then
        assertThatThrownBy(() -> CallbackUrlGenerator.validateCallbackUrlOnResponse(expectedUrl, actualUrl))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("does not match");
    }
    
    @Test
    void shouldRejectNullCallbackUrls() {
        // When/Then
        assertThatThrownBy(() -> CallbackUrlGenerator.validateCallbackUrlOnResponse(null, "https://example.com"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot be null");
        
        assertThatThrownBy(() -> CallbackUrlGenerator.validateCallbackUrlOnResponse("https://example.com", null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot be null");
    }
}
