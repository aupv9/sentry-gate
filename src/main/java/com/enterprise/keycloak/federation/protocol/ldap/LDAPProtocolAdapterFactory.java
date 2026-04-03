package com.enterprise.keycloak.federation.protocol.ldap;

import com.enterprise.keycloak.federation.protocol.CircuitBreakerAlertEmitter;
import com.enterprise.keycloak.federation.protocol.ProtocolAdapter;
import com.enterprise.keycloak.federation.protocol.ProtocolAdapterFactory;
import com.enterprise.keycloak.federation.protocol.ResilientProtocolAdapter;
import com.enterprise.keycloak.federation.resilience.ResilienceProvider;
import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;

/**
 * Factory for creating LDAP protocol adapter instances with resilience patterns.
 */
public class LDAPProtocolAdapterFactory implements ProtocolAdapterFactory {
    
    private static final String PROVIDER_ID = "ldap";
    private static final String PROTOCOL_TYPE = "ldap";
    
    @Override
    public ProtocolAdapter create(KeycloakSession session) {
        ResilienceProvider resilienceProvider = session.getProvider(ResilienceProvider.class);
        
        LDAPProtocolAdapter adapter = new LDAPProtocolAdapter();
        
        // Wrap with resilience if provider is available
        if (resilienceProvider != null) {
            com.enterprise.keycloak.federation.cache.CacheProvider cacheProvider = 
                session.getProvider(com.enterprise.keycloak.federation.cache.CacheProvider.class);
            
            if (cacheProvider != null) {
                // Create simple alert emitter
                CircuitBreakerAlertEmitter alertEmitter = alert -> 
                    org.slf4j.LoggerFactory.getLogger(LDAPProtocolAdapterFactory.class)
                        .warn("Circuit Breaker Alert: {} - {}", alert.getState(), alert.getMessage());
                
                return new ResilientProtocolAdapter(adapter, resilienceProvider, cacheProvider, alertEmitter);
            }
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
