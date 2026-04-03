package com.enterprise.keycloak.federation.enricher;

import org.keycloak.models.UserModel;
import org.keycloak.provider.Provider;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Provider interface for enriching user claims with external data.
 * Supports both synchronous and asynchronous enrichment.
 */
public interface ClaimEnricherProvider extends Provider {

    /**
     * Enrich user attributes with external data asynchronously.
     * Executes multiple enrichers in parallel.
     *
     * @param user            the user model
     * @param existingClaims  existing claims to enrich
     * @param enrichers       list of enrichment configurations
     * @return CompletableFuture with enriched claims
     */
    CompletableFuture<Map<String, Object>> enrichClaimsAsync(
            UserModel user,
            Map<String, Object> existingClaims,
            List<EnrichmentConfig> enrichers
    );

    /**
     * Enrich user attributes with external data synchronously.
     * Blocks until all enrichments complete or timeout.
     *
     * @param user            the user model
     * @param existingClaims  existing claims to enrich
     * @param enrichers       list of enrichment configurations
     * @param timeout         maximum time to wait for enrichment
     * @return enriched claims
     */
    Map<String, Object> enrichClaimsSync(
            UserModel user,
            Map<String, Object> existingClaims,
            List<EnrichmentConfig> enrichers,
            Duration timeout
    );

    /**
     * Enrich user attributes with external data synchronously using default timeout (3 seconds).
     *
     * @param user            the user model
     * @param existingClaims  existing claims to enrich
     * @param enrichers       list of enrichment configurations
     * @return enriched claims
     */
    default Map<String, Object> enrichClaimsSync(
            UserModel user,
            Map<String, Object> existingClaims,
            List<EnrichmentConfig> enrichers
    ) {
        return enrichClaimsSync(user, existingClaims, enrichers, Duration.ofSeconds(3));
    }

    /**
     * Call a single enrichment API.
     *
     * @param user            the user model
     * @param existingClaims  existing claims
     * @param enrichmentConfig enrichment configuration
     * @return CompletableFuture with enrichment response
     */
    CompletableFuture<Map<String, Object>> callEnrichmentApi(
            UserModel user,
            Map<String, Object> existingClaims,
            EnrichmentConfig enrichmentConfig
    );
}
