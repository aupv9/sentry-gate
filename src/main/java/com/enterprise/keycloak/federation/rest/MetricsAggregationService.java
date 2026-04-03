package com.enterprise.keycloak.federation.rest;

import com.enterprise.keycloak.federation.metrics.FederationMetricsProvider;
import com.enterprise.keycloak.federation.registry.DynamicIdPRegistry;
import com.enterprise.keycloak.federation.registry.IdPConfig;
import com.enterprise.keycloak.federation.resilience.ResilienceProvider;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.HistogramSnapshot;
import io.micrometer.core.instrument.distribution.ValueAtPercentile;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Service for aggregating federation metrics
 */
public class MetricsAggregationService {
    
    private static final Logger logger = LoggerFactory.getLogger(MetricsAggregationService.class);
    
    private final KeycloakSession session;
    
    public MetricsAggregationService(KeycloakSession session) {
        this.session = session;
    }
    
    /**
     * Get aggregated metrics for the realm
     */
    public AggregatedMetrics getAggregatedMetrics(RealmModel realm) {
        FederationMetricsProvider metricsProvider = session.getProvider(FederationMetricsProvider.class);
        if (metricsProvider == null) {
            throw new IllegalStateException("Metrics provider not available");
        }
        
        MeterRegistry meterRegistry = metricsProvider.getMeterRegistry();
        
        // Get authentications by IdP
        Map<String, Long> authenticationsByIdp = getAuthenticationsByIdp(realm, meterRegistry);
        
        // Get routing decision latency
        AggregatedMetrics.LatencyPercentiles routingLatency = getRoutingLatency(meterRegistry);
        
        // Get IdP latency
        Map<String, AggregatedMetrics.LatencyPercentiles> idpLatency = getIdpLatency(realm, meterRegistry);
        
        // Get cache metrics
        long cacheHits = getCacheHits(meterRegistry);
        long cacheMisses = getCacheMisses(meterRegistry);
        double cacheHitRatio = calculateCacheHitRatio(cacheHits, cacheMisses);
        
        // Get circuit breaker states
        Map<String, String> circuitBreakerStates = getCircuitBreakerStates(realm);
        
        // Get enrichment statistics
        Map<String, AggregatedMetrics.EnrichmentStats> enrichmentStats = getEnrichmentStatistics(meterRegistry);
        
        // Get routing metrics
        long totalRoutingDecisions = getTotalRoutingDecisions(meterRegistry);
        long routingErrors = getRoutingErrors(meterRegistry);
        
        return AggregatedMetrics.builder()
                .authenticationsByIdp(authenticationsByIdp)
                .routingDecisionLatency(routingLatency)
                .idpLatency(idpLatency)
                .cacheHitRatio(cacheHitRatio)
                .cacheHits(cacheHits)
                .cacheMisses(cacheMisses)
                .circuitBreakerStates(circuitBreakerStates)
                .enrichmentStatistics(enrichmentStats)
                .totalRoutingDecisions(totalRoutingDecisions)
                .routingErrors(routingErrors)
                .build();
    }
    
    private Map<String, Long> getAuthenticationsByIdp(RealmModel realm, MeterRegistry meterRegistry) {
        Map<String, Long> authsByIdp = new HashMap<>();
        
        DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
        if (registry == null) {
            return authsByIdp;
        }
        
        List<IdPConfig> idps = registry.listIdPs(realm);
        
        for (IdPConfig idp : idps) {
            long totalAuths = 0;
            
            // Get success counter
            Counter successCounter = meterRegistry.find("keycloak.federation.idp.authentications.total")
                    .tag("realm", realm.getName())
                    .tag("idp", idp.getId())
                    .tag("status", "success")
                    .counter();
            
            if (successCounter != null) {
                totalAuths += (long) successCounter.count();
            }
            
            // Get failure counter
            Counter failureCounter = meterRegistry.find("keycloak.federation.idp.authentications.total")
                    .tag("realm", realm.getName())
                    .tag("idp", idp.getId())
                    .tag("status", "failure")
                    .counter();
            
            if (failureCounter != null) {
                totalAuths += (long) failureCounter.count();
            }
            
            if (totalAuths > 0) {
                authsByIdp.put(idp.getId(), totalAuths);
            }
        }
        
        return authsByIdp;
    }
    
    private AggregatedMetrics.LatencyPercentiles getRoutingLatency(MeterRegistry meterRegistry) {
        Timer routingTimer = meterRegistry.find("keycloak.federation.routing.latency").timer();
        
        if (routingTimer == null) {
            return new AggregatedMetrics.LatencyPercentiles(0, 0, 0, 0, 0);
        }
        
        HistogramSnapshot snapshot = routingTimer.takeSnapshot();
        
        double p50 = getPercentileValue(snapshot, 0.5);
        double p95 = getPercentileValue(snapshot, 0.95);
        double p99 = getPercentileValue(snapshot, 0.99);
        double mean = snapshot.mean(TimeUnit.MILLISECONDS);
        double max = snapshot.max(TimeUnit.MILLISECONDS);
        
        return new AggregatedMetrics.LatencyPercentiles(p50, p95, p99, mean, max);
    }
    
    private Map<String, AggregatedMetrics.LatencyPercentiles> getIdpLatency(RealmModel realm, MeterRegistry meterRegistry) {
        Map<String, AggregatedMetrics.LatencyPercentiles> idpLatency = new HashMap<>();
        
        DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
        if (registry == null) {
            return idpLatency;
        }
        
        List<IdPConfig> idps = registry.listIdPs(realm);
        
        for (IdPConfig idp : idps) {
            Timer idpTimer = meterRegistry.find("keycloak.federation.idp.latency")
                    .tag("realm", realm.getName())
                    .tag("idp", idp.getId())
                    .timer();
            
            if (idpTimer != null && idpTimer.count() > 0) {
                HistogramSnapshot snapshot = idpTimer.takeSnapshot();
                
                double p50 = getPercentileValue(snapshot, 0.5);
                double p95 = getPercentileValue(snapshot, 0.95);
                double p99 = getPercentileValue(snapshot, 0.99);
                double mean = snapshot.mean(TimeUnit.MILLISECONDS);
                double max = snapshot.max(TimeUnit.MILLISECONDS);
                
                idpLatency.put(idp.getId(), new AggregatedMetrics.LatencyPercentiles(p50, p95, p99, mean, max));
            }
        }
        
        return idpLatency;
    }
    
    private long getCacheHits(MeterRegistry meterRegistry) {
        Counter cacheHitsCounter = meterRegistry.find("keycloak.federation.cache.hits.total").counter();
        return cacheHitsCounter != null ? (long) cacheHitsCounter.count() : 0;
    }
    
    private long getCacheMisses(MeterRegistry meterRegistry) {
        Counter cacheMissesCounter = meterRegistry.find("keycloak.federation.cache.misses.total").counter();
        return cacheMissesCounter != null ? (long) cacheMissesCounter.count() : 0;
    }
    
    private double calculateCacheHitRatio(long hits, long misses) {
        long total = hits + misses;
        return total > 0 ? (double) hits / total : 0.0;
    }
    
    private Map<String, String> getCircuitBreakerStates(RealmModel realm) {
        Map<String, String> states = new HashMap<>();
        
        ResilienceProvider resilienceProvider = session.getProvider(ResilienceProvider.class);
        if (resilienceProvider == null) {
            return states;
        }
        
        DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
        if (registry == null) {
            return states;
        }
        
        List<IdPConfig> idps = registry.listIdPs(realm);
        
        for (IdPConfig idp : idps) {
            try {
                String state = resilienceProvider.getCircuitBreakerState(idp.getId());
                states.put(idp.getId(), state);
            } catch (Exception e) {
                logger.debug("Could not get circuit breaker state for IdP: {}", idp.getId());
                states.put(idp.getId(), "UNKNOWN");
            }
        }
        
        return states;
    }
    
    private Map<String, AggregatedMetrics.EnrichmentStats> getEnrichmentStatistics(MeterRegistry meterRegistry) {
        Map<String, AggregatedMetrics.EnrichmentStats> enrichmentStats = new HashMap<>();
        
        // Find all enrichment counters
        meterRegistry.find("keycloak.federation.enrichment.calls.total").counters().forEach(counter -> {
            String enricherName = counter.getId().getTag("enricher");
            String status = counter.getId().getTag("status");
            
            if (enricherName != null && status != null) {
                AggregatedMetrics.EnrichmentStats stats = enrichmentStats.computeIfAbsent(
                        enricherName,
                        k -> new AggregatedMetrics.EnrichmentStats()
                );
                
                long count = (long) counter.count();
                
                if ("success".equals(status)) {
                    stats.setSuccessfulCalls(count);
                } else if ("failure".equals(status)) {
                    stats.setFailedCalls(count);
                }
                
                stats.setTotalCalls(stats.getSuccessfulCalls() + stats.getFailedCalls());
            }
        });
        
        // Get latency for each enricher
        enrichmentStats.forEach((enricherName, stats) -> {
            Timer enrichmentTimer = meterRegistry.find("keycloak.federation.enrichment.latency")
                    .tag("enricher", enricherName)
                    .timer();
            
            if (enrichmentTimer != null && enrichmentTimer.count() > 0) {
                HistogramSnapshot snapshot = enrichmentTimer.takeSnapshot();
                
                double p50 = getPercentileValue(snapshot, 0.5);
                double p95 = getPercentileValue(snapshot, 0.95);
                double p99 = getPercentileValue(snapshot, 0.99);
                double mean = snapshot.mean(TimeUnit.MILLISECONDS);
                double max = snapshot.max(TimeUnit.MILLISECONDS);
                
                stats.setLatency(new AggregatedMetrics.LatencyPercentiles(p50, p95, p99, mean, max));
            }
        });
        
        return enrichmentStats;
    }
    
    private long getTotalRoutingDecisions(MeterRegistry meterRegistry) {
        Counter routingCounter = meterRegistry.find("keycloak.federation.routing.decisions.total").counter();
        return routingCounter != null ? (long) routingCounter.count() : 0;
    }
    
    private long getRoutingErrors(MeterRegistry meterRegistry) {
        Counter errorsCounter = meterRegistry.find("keycloak.federation.routing.errors.total").counter();
        return errorsCounter != null ? (long) errorsCounter.count() : 0;
    }
    
    private double getPercentileValue(HistogramSnapshot snapshot, double percentile) {
        ValueAtPercentile[] percentiles = snapshot.percentileValues();
        for (ValueAtPercentile vap : percentiles) {
            if (Math.abs(vap.percentile() - percentile) < 0.01) {
                return vap.value(TimeUnit.MILLISECONDS);
            }
        }
        return 0.0;
    }
}
