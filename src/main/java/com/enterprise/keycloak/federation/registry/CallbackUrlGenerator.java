package com.enterprise.keycloak.federation.registry;

import org.jboss.logging.Logger;
import org.keycloak.models.RealmModel;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Generates unique callback URLs for partner IdPs.
 * Supports both OIDC redirect_uri and SAML ACS URL generation.
 */
public class CallbackUrlGenerator {
    
    private static final Logger logger = Logger.getLogger(CallbackUrlGenerator.class);
    
    private static final String OIDC_CALLBACK_PATH = "/auth/realms/{realm}/broker/{idp}/endpoint";
    private static final String SAML_ACS_PATH = "/auth/realms/{realm}/broker/{idp}/endpoint/clients/{client}";
    
    /**
     * Generate OIDC redirect URI for partner IdP.
     * Format: https://{keycloak-host}/auth/realms/{realm}/broker/{idp-id}/endpoint
     * 
     * @param keycloakBaseUrl the base URL of Keycloak instance
     * @param realm the realm model
     * @param idpId the IdP identifier
     * @return generated redirect URI
     */
    public static String generateOidcRedirectUri(String keycloakBaseUrl, RealmModel realm, String idpId) {
        if (keycloakBaseUrl == null || keycloakBaseUrl.isEmpty()) {
            throw new IllegalArgumentException("Keycloak base URL is required");
        }
        
        if (realm == null) {
            throw new IllegalArgumentException("Realm is required");
        }
        
        if (idpId == null || idpId.isEmpty()) {
            throw new IllegalArgumentException("IdP ID is required");
        }
        
        // Remove trailing slash from base URL
        String baseUrl = keycloakBaseUrl.endsWith("/") 
                ? keycloakBaseUrl.substring(0, keycloakBaseUrl.length() - 1) 
                : keycloakBaseUrl;
        
        // Build redirect URI
        String redirectUri = baseUrl + OIDC_CALLBACK_PATH
                .replace("{realm}", encodePathSegment(realm.getName()))
                .replace("{idp}", encodePathSegment(idpId));
        
        logger.debugf("Generated OIDC redirect URI for IdP %s: %s", idpId, redirectUri);
        
        return redirectUri;
    }
    
    /**
     * Generate SAML Assertion Consumer Service (ACS) URL for partner IdP.
     * Format: https://{keycloak-host}/auth/realms/{realm}/broker/{idp-id}/endpoint/clients/{client-id}
     * 
     * @param keycloakBaseUrl the base URL of Keycloak instance
     * @param realm the realm model
     * @param idpId the IdP identifier
     * @return generated ACS URL
     */
    public static String generateSamlAcsUrl(String keycloakBaseUrl, RealmModel realm, String idpId) {
        if (keycloakBaseUrl == null || keycloakBaseUrl.isEmpty()) {
            throw new IllegalArgumentException("Keycloak base URL is required");
        }
        
        if (realm == null) {
            throw new IllegalArgumentException("Realm is required");
        }
        
        if (idpId == null || idpId.isEmpty()) {
            throw new IllegalArgumentException("IdP ID is required");
        }
        
        // Remove trailing slash from base URL
        String baseUrl = keycloakBaseUrl.endsWith("/") 
                ? keycloakBaseUrl.substring(0, keycloakBaseUrl.length() - 1) 
                : keycloakBaseUrl;
        
        // Generate unique client identifier for this partner
        String clientId = generateClientId(idpId);
        
        // Build ACS URL
        String acsUrl = baseUrl + SAML_ACS_PATH
                .replace("{realm}", encodePathSegment(realm.getName()))
                .replace("{idp}", encodePathSegment(idpId))
                .replace("{client}", encodePathSegment(clientId));
        
        logger.debugf("Generated SAML ACS URL for IdP %s: %s", idpId, acsUrl);
        
        return acsUrl;
    }
    
    /**
     * Generate unique client identifier for SAML partner.
     * Uses IdP ID as base with a unique suffix.
     * 
     * @param idpId the IdP identifier
     * @return generated client ID
     */
    private static String generateClientId(String idpId) {
        // Use IdP ID as base for client ID
        // In production, you might want to use a more sophisticated approach
        return idpId + "-client";
    }
    
    /**
     * Validate callback URL format and security.
     * Ensures the URL is properly formatted and doesn't contain malicious content.
     * 
     * @param callbackUrl the callback URL to validate
     * @return true if valid
     * @throws ValidationException if validation fails
     */
    public static boolean validateCallbackUrl(String callbackUrl) throws ValidationException {
        if (callbackUrl == null || callbackUrl.isEmpty()) {
            throw new ValidationException("Callback URL cannot be empty");
        }
        
        // Check URL format
        if (!callbackUrl.startsWith("https://") && !callbackUrl.startsWith("http://")) {
            throw new ValidationException("Callback URL must use HTTP or HTTPS protocol");
        }
        
        // Check for common injection patterns
        if (callbackUrl.contains("javascript:") || callbackUrl.contains("<script")) {
            throw new ValidationException("Callback URL contains potentially malicious content");
        }
        
        // Check URL length
        if (callbackUrl.length() > 1024) {
            throw new ValidationException("Callback URL exceeds maximum length of 1024 characters");
        }
        
        logger.debugf("Callback URL validation passed: %s", callbackUrl);
        
        return true;
    }
    
    /**
     * Validate callback URL on authentication response.
     * Ensures the callback URL in the response matches the expected URL.
     * 
     * @param expectedUrl the expected callback URL
     * @param actualUrl the actual callback URL from response
     * @return true if URLs match
     * @throws ValidationException if validation fails
     */
    public static boolean validateCallbackUrlOnResponse(String expectedUrl, String actualUrl) 
            throws ValidationException {
        if (expectedUrl == null || actualUrl == null) {
            throw new ValidationException("Callback URLs cannot be null");
        }
        
        // Normalize URLs for comparison (remove trailing slashes, query parameters)
        String normalizedExpected = normalizeUrl(expectedUrl);
        String normalizedActual = normalizeUrl(actualUrl);
        
        if (!normalizedExpected.equals(normalizedActual)) {
            logger.warnf("Callback URL mismatch. Expected: %s, Actual: %s", 
                    normalizedExpected, normalizedActual);
            throw new ValidationException("Callback URL does not match expected value");
        }
        
        logger.debugf("Callback URL validation on response passed");
        
        return true;
    }
    
    /**
     * Normalize URL for comparison.
     * Removes trailing slashes and query parameters.
     * 
     * @param url the URL to normalize
     * @return normalized URL
     */
    private static String normalizeUrl(String url) {
        if (url == null) {
            return null;
        }
        
        // Remove query parameters
        int queryIndex = url.indexOf('?');
        if (queryIndex > 0) {
            url = url.substring(0, queryIndex);
        }
        
        // Remove fragment
        int fragmentIndex = url.indexOf('#');
        if (fragmentIndex > 0) {
            url = url.substring(0, fragmentIndex);
        }
        
        // Remove trailing slash
        if (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        
        return url;
    }
    
    /**
     * URL encode a path segment.
     * 
     * @param segment the path segment to encode
     * @return encoded segment
     */
    private static String encodePathSegment(String segment) {
        try {
            return URLEncoder.encode(segment, StandardCharsets.UTF_8.toString())
                    .replace("+", "%20"); // Replace + with %20 for path segments
        } catch (Exception e) {
            logger.warnf(e, "Failed to encode path segment: %s", segment);
            return segment;
        }
    }
}
