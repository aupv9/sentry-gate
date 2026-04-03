package com.enterprise.keycloak.federation.protocol;

import com.enterprise.keycloak.federation.cache.CacheProvider;
import com.enterprise.keycloak.federation.resilience.ResilienceProvider;

/**
 * Factory for creating resilient protocol adapters.
 * Wraps protocol adapters with circuit breaker protection.
 */
public class ResilientProtocolAdapterFactory {
    
    private final ResilienceProvider resilienceProvider;
    private final CacheProvider cacheProvider;
    private final CircuitBreakerAlertEmitter alertEmitter;
    
    public ResilientProtocolAdapterFactory(ResilienceProvider resilienceProvider,
                                            CacheProvider cacheProvider,
                                            CircuitBreakerAlertEmitter alertEmitter) {
        this.resilienceProvider = resilienceProvider;
        this.cacheProvider = cacheProvider;
        this.alertEmitter = alertEmitter;
    }
    
    public ResilientProtocolAdapterFactory(ResilienceProvider resilienceProvider,
                                            CacheProvider cacheProvider) {
        this(resilienceProvider, cacheProvider, new LoggingCircuitBreakerAlertEmitter());
    }
    
    /**
     * Wrap a protocol adapter with circuit breaker protection.
     *
     * @param adapter The protocol adapter to wrap
     * @return Resilient protocol adapter
     */
    public ProtocolAdapter createResilientAdapter(ProtocolAdapter adapter) {
        if (adapter instanceof ResilientProtocolAdapter) {
            // Already wrapped
            return adapter;
        }
        
        return new ResilientProtocolAdapter(adapter, resilienceProvider, cacheProvider, alertEmitter);
    }
    
    /**
     * Get the underlying adapter from a resilient adapter.
     *
     * @param adapter The adapter (may be wrapped)
     * @return The underlying adapter
     */
    public ProtocolAdapter unwrap(ProtocolAdapter adapter) {
        if (adapter instanceof ResilientProtocolAdapter) {
            return ((ResilientProtocolAdapter) adapter).getDelegate();
        }
        return adapter;
    }
}
