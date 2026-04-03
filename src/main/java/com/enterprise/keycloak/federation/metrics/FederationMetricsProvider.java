package com.enterprise.keycloak.federation.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.prometheus.PrometheusMeterRegistry;
import org.keycloak.provider.Provider;

/**
 * Provider interface for federation metrics
 */
public interface FederationMetricsProvider extends Provider {
    
    /**
     * Get the federation metrics instance
     */
    FederationMetrics getMetrics();
    
    /**
     * Get the meter registry
     */
    MeterRegistry getMeterRegistry();
    
    /**
     * Get Prometheus-formatted metrics output
     */
    String getPrometheusMetrics();
}
