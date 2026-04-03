package com.enterprise.keycloak.federation.registry;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Request DTO for creating or updating IdP configuration
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IdPConfigRequest {
    
    /**
     * Unique identifier for the IdP (optional for creation, auto-generated if not provided)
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
     * Whether the IdP is enabled (default: true)
     */
    @Builder.Default
    private boolean enabled = true;
    
    /**
     * Protocol-specific configuration
     */
    private Map<String, Object> config;
    
    /**
     * Attribute mappers configuration
     */
    private List<Map<String, Object>> mappers;
}
