package com.enterprise.keycloak.federation.cache;

/**
 * Utility class for generating consistent cache keys
 */
public class CacheKeyGenerator {
    
    private static final String SEPARATOR = ":";
    
    // Key prefixes
    private static final String IDP_METADATA_PREFIX = "idp:metadata";
    private static final String IDP_DISCOVERY_PREFIX = "idp:discovery";
    private static final String IDP_SAML_METADATA_PREFIX = "idp:saml-metadata";
    private static final String ROUTING_RULES_PREFIX = "routing:rules";
    private static final String CIRCUIT_STATE_PREFIX = "circuit:state";
    private static final String ENRICHMENT_PREFIX = "enrichment";
    
    /**
     * Generate key for IdP metadata
     * 
     * @param idpId IdP identifier
     * @return Cache key
     */
    public static String idpMetadata(String idpId) {
        return IDP_METADATA_PREFIX + SEPARATOR + idpId;
    }
    
    /**
     * Generate key for OIDC discovery document
     * 
     * @param idpId IdP identifier
     * @return Cache key
     */
    public static String oidcDiscovery(String idpId) {
        return IDP_DISCOVERY_PREFIX + SEPARATOR + idpId;
    }
    
    /**
     * Generate key for SAML metadata
     * 
     * @param idpId IdP identifier
     * @return Cache key
     */
    public static String samlMetadata(String idpId) {
        return IDP_SAML_METADATA_PREFIX + SEPARATOR + idpId;
    }
    
    /**
     * Generate key for routing rules by realm
     * 
     * @param realmId Realm identifier
     * @return Cache key
     */
    public static String routingRules(String realmId) {
        return ROUTING_RULES_PREFIX + SEPARATOR + realmId;
    }
    
    /**
     * Generate key for circuit breaker state
     * 
     * @param idpId IdP identifier
     * @return Cache key
     */
    public static String circuitState(String idpId) {
        return CIRCUIT_STATE_PREFIX + SEPARATOR + idpId;
    }
    
    /**
     * Generate key for enrichment data
     * 
     * @param userId User identifier
     * @param enricherId Enricher identifier
     * @return Cache key
     */
    public static String enrichment(String userId, String enricherId) {
        return ENRICHMENT_PREFIX + SEPARATOR + userId + SEPARATOR + enricherId;
    }
    
    /**
     * Generate pattern for invalidating all IdP-related keys
     * 
     * @param idpId IdP identifier
     * @return Cache key pattern
     */
    public static String idpPattern(String idpId) {
        return "idp:*" + SEPARATOR + idpId;
    }
    
    /**
     * Generate pattern for invalidating all routing rules
     * 
     * @param realmId Realm identifier
     * @return Cache key pattern
     */
    public static String routingRulesPattern(String realmId) {
        return ROUTING_RULES_PREFIX + SEPARATOR + realmId + "*";
    }
}
