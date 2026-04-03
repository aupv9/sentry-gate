package com.enterprise.keycloak.federation.audit;

/**
 * Types of federation events that can be emitted
 */
public enum FederationEventType {
    /**
     * IdP selection decision made by routing engine
     */
    FEDERATION_ROUTE_DECISION,
    
    /**
     * User successfully authenticated via federated IdP
     */
    FEDERATION_AUTH_SUCCESS,
    
    /**
     * Authentication failed at federated IdP
     */
    FEDERATION_AUTH_FAILURE,
    
    /**
     * Token claims enriched from external API
     */
    FEDERATION_TOKEN_ENRICHED,
    
    /**
     * New IdP registered via API
     */
    FEDERATION_IDP_REGISTERED,
    
    /**
     * IdP configuration updated
     */
    FEDERATION_IDP_UPDATED,
    
    /**
     * IdP removed from registry
     */
    FEDERATION_IDP_DELETED,
    
    /**
     * Circuit breaker opened for IdP
     */
    FEDERATION_CIRCUIT_OPENED,
    
    /**
     * Circuit breaker closed for IdP
     */
    FEDERATION_CIRCUIT_CLOSED,
    
    /**
     * Routing rule created
     */
    FEDERATION_RULE_CREATED,
    
    /**
     * Routing rule updated
     */
    FEDERATION_RULE_UPDATED,
    
    /**
     * Routing rule deleted
     */
    FEDERATION_RULE_DELETED,
    
    /**
     * IdP configuration created (alias for FEDERATION_IDP_REGISTERED)
     */
    FEDERATION_IDP_CREATED,
    
    /**
     * Enrichment configuration changed
     */
    FEDERATION_ENRICHMENT_CONFIG_CHANGED,
    
    /**
     * Certificate changed for SAML IdP
     */
    FEDERATION_CERTIFICATE_CHANGED
}
