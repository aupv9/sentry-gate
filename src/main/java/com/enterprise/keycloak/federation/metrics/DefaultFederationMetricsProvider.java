package com.enterprise.keycloak.federation.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.prometheus.PrometheusConfig;
import io.micrometer.prometheus.PrometheusMeterRegistry;
import org.keycloak.models.KeycloakSession;

/**
 * Default implementation of FederationMetricsProvider using Prometheus
 */
public class DefaultFederationMetricsProvider implements FederationMetricsProvider {
    
    private final PrometheusMeterRegistry prometheusMeterRegistry;
    private final FederationMetrics federationMetrics;
    
    public DefaultFederationMetricsProvider(KeycloakSession session, 
                                             PrometheusMeterRegistry prometheusMeterRegistry) {
        this.prometheusMeterRegistry = prometheusMeterRegistry;
        this.federationMetrics = new FederationMetrics(prometheusMeterRegistry);
    }
    
    @Override
    public FederationMetrics getMetrics() {
        return federationMetrics;
    }
    
    @Override
    public MeterRegistry getMeterRegistry() {
        return prometheusMeterRegistry;
    }
    
    @Override
    public String getPrometheusMetrics() {
        return prometheusMeterRegistry.scrape();
    }
    
    @Override
    public void close() {
        // Cleanup if needed
    }
}
