package com.enterprise.keycloak.federation.registry;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Identity Provider configuration DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IdPConfig {
    
    /**
     * Unique identifier for the IdP
     */
    private String id;
    
    /**
     * Display name for the IdP
     */
    private String displayName;
    
    /**
     * Protocol type (OIDC, SAML, LDAP)
     */
    private String protocol;
    
    /**
     * Whether the IdP is enabled
     */
    private boolean enabled;
    
    /**
     * Protocol-specific configuration
     */
    private Map<String, Object> config;
    
    /**
     * Attribute mappers configuration
     */
    private List<Map<String, Object>> mappers;
    
    /**
     * Creation timestamp
     */
    private Instant createdAt;
    
    /**
     * Last update timestamp
     */
    private Instant updatedAt;
    
    /**
     * OIDC redirect URI (callback URL) for this IdP.
     * Generated automatically for partner IdPs.
     */
    private String redirectUri;
    
    /**
     * SAML Assertion Consumer Service (ACS) URL for this IdP.
     * Generated automatically for partner IdPs.
     */
    private String acsUrl;
}
