package com.enterprise.keycloak.federation.enricher;

import lombok.*;

import java.util.Map;

/**
 * Configuration for a single enrichment API call.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EnrichmentConfig {

    /**
     * Unique identifier for this enrichment configuration
     */
    private String id;

    /**
     * Display name for this enrichment
     */
    private String name;

    /**
     * API endpoint URL (supports variable substitution like {userId})
     */
    private String url;

    /**
     * HTTP method (GET, POST, etc.)
     */
    @Builder.Default
    private String method = "GET";

    /**
     * Timeout in milliseconds
     */
    @Builder.Default
    private int timeoutMs = 3000;

    /**
     * HTTP headers to include in the request
     */
    private Map<String, String> headers;

    /**
     * Mapping configuration for response attributes
     */
    private Map<String, String> mapping;

    /**
     * Whether this enrichment is optional (doesn't block token issuance if it fails)
     */
    @Builder.Default
    private boolean optional = true;

    /**
     * Whether this enrichment is enabled
     */
    @Builder.Default
    private boolean enabled = true;
}
