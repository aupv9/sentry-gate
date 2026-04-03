package com.enterprise.keycloak.federation.enricher;

import org.keycloak.provider.ProviderFactory;

/**
 * Factory interface for creating ClaimEnricherProvider instances.
 */
public interface ClaimEnricherProviderFactory extends ProviderFactory<ClaimEnricherProvider> {
}
