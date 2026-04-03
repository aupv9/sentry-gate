package com.enterprise.keycloak.federation.enricher;

/**
 * Exception thrown when claim enrichment fails.
 */
public class EnrichmentException extends RuntimeException {

    private final boolean optional;

    public EnrichmentException(String message, boolean optional) {
        super(message);
        this.optional = optional;
    }

    public EnrichmentException(String message, Throwable cause, boolean optional) {
        super(message, cause);
        this.optional = optional;
    }

    /**
     * Check if this enrichment was optional.
     *
     * @return true if optional, false if required
     */
    public boolean isOptional() {
        return optional;
    }
}
