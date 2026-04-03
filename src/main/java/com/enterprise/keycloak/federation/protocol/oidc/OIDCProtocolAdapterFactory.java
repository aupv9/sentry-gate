package com.enterprise.keycloak.federation.protocol.oidc;

import com.enterprise.keycloak.federation.cache.CacheProvider;
import com.enterprise.keycloak.federation.protocol.ProtocolAdapter;
import com.enterprise.keycloak.federation.protocol.ProtocolAdapterFactory;
import com.enterprise.keycloak.federation.protocol.ResilientProtocolAdapter;
import com.enterprise.keycloak.federation.resilience.ResilienceProvider;
import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;

/**
 * Factory for creating OIDC protocol adapter instances with resilience patterns.
 */
public class OIDCProtocolAdapterFactory implements ProtocolAdapterFactory {
    
    private static final String PROVIDER_ID = "oidc";
    private static final String PROTOCOL_TYPE = "oidc";
    
    @Override
    public ProtocolAdapter create(KeycloakSession session) {
        CacheProvider cacheProvider = session.getProvider(CacheProvider.class);
        ResilienceProvider resilienceProvider = session.getProvider(ResilienceProvider.class);
        
        OIDCProtocolAdapter adapter = new OIDCProtocolAdapter(cacheProvider);
        
        // Wrap with resilience if provider is available
        if (resilienceProvider != null && cacheProvider != null) {
            // Create simple alert emitter
            com.enterprise.keycloak.federation.protocol.CircuitBreakerAlertEmitter alertEmitter = alert -> 
                org.slf4j.LoggerFactory.getLogger(OIDCProtocolAdapterFactory.class)
                    .warn("Circuit Breaker Alert: {} - {}", alert.getState(), alert.getMessage());
            
            return new ResilientProtocolAdapter(adapter, resilienceProvider, cacheProvider, alertEmitter);
        }
        
        return adapter;
    }
    
    @Override
    public void init(Config.Scope config) {
        // No initialization needed
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // No post-initialization needed
    }
    
    @Override
    public void close() {
        // No resources to close
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
    
    @Override
    public String getProtocolType() {
        return PROTOCOL_TYPE;
    }
}
