package com.enterprise.keycloak.federation.protocol;

import org.keycloak.provider.Provider;

import java.util.Optional;

/**
 * Provider for managing protocol adapters.
 * Provides access to registered protocol adapters by protocol type.
 */
public interface ProtocolAdapterProvider extends Provider {
    
    /**
     * Get protocol adapter for the specified protocol type.
     *
     * @param protocolType Protocol type (oidc, saml, ldap)
     * @return Protocol adapter if registered, empty otherwise
     */
    Optional<ProtocolAdapter> getAdapter(String protocolType);
    
    /**
     * Check if adapter is registered for protocol type.
     *
     * @param protocolType Protocol type to check
     * @return true if adapter is registered
     */
    boolean hasAdapter(String protocolType);
}
