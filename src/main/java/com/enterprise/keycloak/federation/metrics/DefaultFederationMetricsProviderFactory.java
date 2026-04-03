package com.enterprise.keycloak.federation.metrics;

import io.micrometer.prometheus.PrometheusConfig;
import io.micrometer.prometheus.PrometheusMeterRegistry;
import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Factory for creating DefaultFederationMetricsProvider instances
 */
public class DefaultFederationMetricsProviderFactory implements FederationMetricsProviderFactory {
    
    private static final Logger logger = LoggerFactory.getLogger(DefaultFederationMetricsProviderFactory.class);
    private static final String PROVIDER_ID = "default";
    
    private PrometheusMeterRegistry prometheusMeterRegistry;
    
    @Override
    public FederationMetricsProvider create(KeycloakSession session) {
        return new DefaultFederationMetricsProvider(session, prometheusMeterRegistry);
    }
    
    @Override
    public void init(Config.Scope config) {
        // Initialize Prometheus registry
        prometheusMeterRegistry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        
        logger.info("Federation metrics provider initialized with Prometheus registry");
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // No post-initialization needed
    }
    
    @Override
    public void close() {
        if (prometheusMeterRegistry != null) {
            prometheusMeterRegistry.close();
        }
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
