package com.enterprise.keycloak.federation.protocol;

import org.keycloak.provider.ProviderFactory;

/**
 * Factory SPI for creating protocol adapter instances.
 * Implementations register protocol adapters for different IdP protocols (OIDC, SAML, LDAP).
 */
public interface ProtocolAdapterFactory extends ProviderFactory<ProtocolAdapter> {
    
    /**
     * Get the protocol type this factory creates adapters for.
     *
     * @return Protocol type identifier (e.g., "oidc", "saml", "ldap")
     */
    String getProtocolType();
}
