package com.enterprise.keycloak.federation.protocol;

import org.keycloak.models.KeycloakSession;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Default implementation of ProtocolAdapterProvider.
 * Manages registered protocol adapters and provides access by protocol type.
 */
public class DefaultProtocolAdapterProvider implements ProtocolAdapterProvider {
    
    private final KeycloakSession session;
    private final Map<String, ProtocolAdapter> adapters;
    
    public DefaultProtocolAdapterProvider(KeycloakSession session) {
        this.session = session;
        this.adapters = new HashMap<>();
        loadAdapters();
    }
    
    private void loadAdapters() {
        // Load all registered protocol adapter factories
        session.getAllProviders(ProtocolAdapter.class).forEach(adapter -> {
            adapters.put(adapter.getProtocolType().toLowerCase(), adapter);
        });
    }
    
    @Override
    public Optional<ProtocolAdapter> getAdapter(String protocolType) {
        if (protocolType == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(adapters.get(protocolType.toLowerCase()));
    }
    
    @Override
    public boolean hasAdapter(String protocolType) {
        return protocolType != null && adapters.containsKey(protocolType.toLowerCase());
    }
    
    @Override
    public void close() {
        // No resources to close
    }
}
