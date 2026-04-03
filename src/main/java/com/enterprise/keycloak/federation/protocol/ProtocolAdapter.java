package com.enterprise.keycloak.federation.protocol;

import com.enterprise.keycloak.federation.registry.IdPConfig;
import com.enterprise.keycloak.federation.router.AuthenticationContext;
import org.keycloak.provider.Provider;

/**
 * Protocol adapter interface for normalizing authentication flows across different IdP protocols.
 * Implementations handle protocol-specific details (OIDC, SAML, LDAP) and provide a unified interface.
 */
public interface ProtocolAdapter extends Provider {
    
    /**
     * Authenticate user against the IdP using protocol-specific flow.
     *
     * @param context Authentication context containing user information
     * @param idpConfig IdP configuration with protocol-specific settings
     * @return Authentication result with user profile and tokens
     * @throws ProtocolException if authentication fails or protocol error occurs
     */
    AuthenticationResult authenticate(AuthenticationContext context, IdPConfig idpConfig) throws ProtocolException;
    
    /**
     * Retrieve user profile from IdP using access token.
     *
     * @param accessToken Access token obtained from authentication
     * @param idpConfig IdP configuration
     * @return User profile with attributes
     * @throws ProtocolException if profile retrieval fails
     */
    UserProfile getUserProfile(String accessToken, IdPConfig idpConfig) throws ProtocolException;
    
    /**
     * Validate token according to protocol-specific rules.
     *
     * @param token Token to validate (access token, ID token, or SAML assertion)
     * @param idpConfig IdP configuration for validation parameters
     * @throws ProtocolException if token is invalid
     */
    void validateToken(String token, IdPConfig idpConfig) throws ProtocolException;
    
    /**
     * Get the protocol type this adapter handles.
     *
     * @return Protocol type (OIDC, SAML, LDAP)
     */
    String getProtocolType();
}
