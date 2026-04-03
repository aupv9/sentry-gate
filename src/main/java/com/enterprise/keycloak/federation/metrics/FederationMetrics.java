package com.enterprise.keycloak.federation.metrics;

import io.micrometer.core.instrument.*;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Central metrics registry for federation operations
 * 
 * Exposes Prometheus-compatible metrics for:
 * - Routing decisions
 * - IdP authentications
 * - Circuit breaker states
 * - Cache performance
 * - Enrichment operations
 */
public class FederationMetrics {
    
    private static final Logger logger = LoggerFactory.getLogger(FederationMetrics.class);
    
    private final MeterRegistry registry;
    
    // Routing metrics
    private final Counter routingDecisionsTotal;
    private final Timer routingLatency;
    private final Counter routingErrors;
    
    // IdP authentication metrics
    private final Map<String, Counter> idpAuthSuccessCounters = new ConcurrentHashMap<>();
    private final Map<String, Counter> idpAuthFailureCounters = new ConcurrentHashMap<>();
    private final Map<String, Timer> idpLatencyTimers = new ConcurrentHashMap<>();
    
    // Circuit breaker metrics
    private final Map<String, Gauge> circuitBreakerStates = new ConcurrentHashMap<>();
    private final Map<String, Counter> circuitBreakerFailures = new ConcurrentHashMap<>();
    private final Map<String, AtomicLongGauge> circuitBreakerLastFailure = new ConcurrentHashMap<>();
    
    // Cache metrics
    private final Counter cacheHits;
    private final Counter cacheMisses;
    private final Counter cacheEvictions;
    private final Gauge cacheSize;
    
    // Enrichment metrics
    private final Map<String, Counter> enrichmentCallsSuccess = new ConcurrentHashMap<>();
    private final Map<String, Counter> enrichmentCallsFailure = new ConcurrentHashMap<>();
    private final Map<String, Timer> enrichmentLatency = new ConcurrentHashMap<>();
    
    // Audit metrics
    private final Counter auditEventsTotal;
    private final Gauge auditBufferSize;
    private final Counter auditEventsDropped;
    
    // State tracking for circuit breakers
    private final Map<String, CircuitBreakerState> circuitBreakerStateMap = new ConcurrentHashMap<>();
    
    public FederationMetrics(MeterRegistry registry) {
        this.registry = registry;
        
        // Initialize routing metrics
        this.routingDecisionsTotal = Counter.builder("keycloak.federation.routing.decisions.total")
                .description("Total number of routing decisions made")
                .register(registry);
        
        this.routingLatency = Timer.builder("keycloak.federation.routing.latency")
                .description("Routing decision latency")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(registry);
        
        this.routingErrors = Counter.builder("keycloak.federation.routing.errors.total")
                .description("Total routing errors")
                .register(registry);
        
        // Initialize cache metrics
        this.cacheHits = Counter.builder("keycloak.federation.cache.hits.total")
                .description("Total cache hits")
                .register(registry);
        
        this.cacheMisses = Counter.builder("keycloak.federation.cache.misses.total")
                .description("Total cache misses")
                .register(registry);
        
        this.cacheEvictions = Counter.builder("keycloak.federation.cache.evictions.total")
                .description("Total cache evictions")
                .register(registry);
        
        this.cacheSize = Gauge.builder("keycloak.federation.cache.size", () -> 0)
                .description("Current cache size")
                .register(registry);
        
        // Initialize audit metrics
        this.auditEventsTotal = Counter.builder("keycloak.federation.audit.events.total")
                .description("Total audit events streamed")
                .register(registry);
        
        this.auditBufferSize = Gauge.builder("keycloak.federation.audit.buffer.size", () -> 0)
                .description("Current audit buffer size")
                .register(registry);
        
        this.auditEventsDropped = Counter.builder("keycloak.federation.audit.events.dropped.total")
                .description("Total audit events dropped")
                .register(registry);
        
        logger.info("Federation metrics initialized");
    }
    
    // Routing metrics
    
    public void recordRoutingDecision(String realm, String idpId, long durationMs) {
        routingDecisionsTotal.increment();
        routingLatency.record(durationMs, TimeUnit.MILLISECONDS);
    }
    
    public Timer.Sample startRoutingTimer() {
        return Timer.start(registry);
    }
    
    public void recordRoutingError(String reason) {
        routingErrors.increment();
    }
    
    // IdP authentication metrics
    
    public void recordIdpAuthSuccess(String realm, String idpId, long durationMs) {
        getIdpAuthSuccessCounter(realm, idpId).increment();
        getIdpLatencyTimer(realm, idpId).record(durationMs, TimeUnit.MILLISECONDS);
    }
    
    public void recordIdpAuthFailure(String realm, String idpId, String errorType) {
        getIdpAuthFailureCounter(realm, idpId).increment();
    }
    
    private Counter getIdpAuthSuccessCounter(String realm, String idpId) {
        return idpAuthSuccessCounters.computeIfAbsent(
                realm + ":" + idpId,
                key -> Counter.builder("keycloak.federation.idp.authentications.total")
                        .description("Total IdP authentications")
                        .tag("realm", realm)
                        .tag("idp", idpId)
                        .tag("status", "success")
                        .register(registry)
        );
    }
    
    private Counter getIdpAuthFailureCounter(String realm, String idpId) {
        return idpAuthFailureCounters.computeIfAbsent(
                realm + ":" + idpId,
                key -> Counter.builder("keycloak.federation.idp.authentications.total")
                        .description("Total IdP authentications")
                        .tag("realm", realm)
                        .tag("idp", idpId)
                        .tag("status", "failure")
                        .register(registry)
        );
    }
    
    private Timer getIdpLatencyTimer(String realm, String idpId) {
        return idpLatencyTimers.computeIfAbsent(
                realm + ":" + idpId,
                key -> Timer.builder("keycloak.federation.idp.latency")
                        .description("IdP authentication latency")
                        .tag("realm", realm)
                        .tag("idp", idpId)
                        .publishPercentiles(0.5, 0.95, 0.99)
                        .register(registry)
        );
    }
    
    // Circuit breaker metrics
    
    public void updateCircuitBreakerState(String realm, String idpId, String state) {
        CircuitBreakerState cbState = circuitBreakerStateMap.computeIfAbsent(
                realm + ":" + idpId,
                key -> new CircuitBreakerState()
        );
        cbState.setState(state);
        
        // Register gauge if not already registered
        circuitBreakerStates.computeIfAbsent(
                realm + ":" + idpId,
                key -> Gauge.builder("keycloak.federation.circuit.state", cbState, CircuitBreakerState::getStateValue)
                        .description("Circuit breaker state (0=CLOSED, 1=OPEN, 2=HALF_OPEN)")
                        .tag("realm", realm)
                        .tag("idp", idpId)
                        .tag("state", state)
                        .register(registry)
        );
    }
    
    public void recordCircuitBreakerFailure(String realm, String idpId) {
        getCircuitBreakerFailureCounter(realm, idpId).increment();
        
        // Update last failure timestamp
        circuitBreakerLastFailure.computeIfAbsent(
                realm + ":" + idpId,
                key -> {
                    AtomicLongGauge gauge = new AtomicLongGauge();
                    Gauge.builder("keycloak.federation.circuit.last.failure", gauge, AtomicLongGauge::get)
                            .description("Last circuit breaker failure timestamp")
                            .tag("realm", realm)
                            .tag("idp", idpId)
                            .register(registry);
                    return gauge;
                }
        ).set(System.currentTimeMillis());
    }
    
    private Counter getCircuitBreakerFailureCounter(String realm, String idpId) {
        return circuitBreakerFailures.computeIfAbsent(
                realm + ":" + idpId,
                key -> Counter.builder("keycloak.federation.circuit.failures.total")
                        .description("Total circuit breaker failures")
                        .tag("realm", realm)
                        .tag("idp", idpId)
                        .register(registry)
        );
    }
    
    // Cache metrics
    
    public void recordCacheHit() {
        cacheHits.increment();
    }
    
    public void recordCacheMiss() {
        cacheMisses.increment();
    }
    
    public void recordCacheEviction() {
        cacheEvictions.increment();
    }
    
    public double getCacheHitRatio() {
        double hits = cacheHits.count();
        double misses = cacheMisses.count();
        double total = hits + misses;
        return total > 0 ? hits / total : 0.0;
    }
    
    // Enrichment metrics
    
    public void recordEnrichmentSuccess(String enricherName, long durationMs) {
        getEnrichmentSuccessCounter(enricherName).increment();
        getEnrichmentLatencyTimer(enricherName).record(durationMs, TimeUnit.MILLISECONDS);
    }
    
    public void recordEnrichmentFailure(String enricherName, String errorType) {
        getEnrichmentFailureCounter(enricherName).increment();
    }
    
    private Counter getEnrichmentSuccessCounter(String enricherName) {
        return enrichmentCallsSuccess.computeIfAbsent(
                enricherName,
                key -> Counter.builder("keycloak.federation.enrichment.calls.total")
                        .description("Total enrichment API calls")
                        .tag("enricher", enricherName)
                        .tag("status", "success")
                        .register(registry)
        );
    }
    
    private Counter getEnrichmentFailureCounter(String enricherName) {
        return enrichmentCallsFailure.computeIfAbsent(
                enricherName,
                key -> Counter.builder("keycloak.federation.enrichment.calls.total")
                        .description("Total enrichment API calls")
                        .tag("enricher", enricherName)
                        .tag("status", "failure")
                        .register(registry)
        );
    }
    
    private Timer getEnrichmentLatencyTimer(String enricherName) {
        return enrichmentLatency.computeIfAbsent(
                enricherName,
                key -> Timer.builder("keycloak.federation.enrichment.latency")
                        .description("Enrichment API call latency")
                        .tag("enricher", enricherName)
                        .publishPercentiles(0.5, 0.95, 0.99)
                        .register(registry)
        );
    }
    
    // Audit metrics
    
    public void recordAuditEvent() {
        auditEventsTotal.increment();
    }
    
    public void recordAuditEventDropped() {
        auditEventsDropped.increment();
    }
    
    /**
     * Get the meter registry
     */
    public MeterRegistry getRegistry() {
        return registry;
    }
    
    /**
     * Helper class for circuit breaker state tracking
     */
    private static class CircuitBreakerState {
        private volatile String state = "CLOSED";
        
        public void setState(String state) {
            this.state = state;
        }
        
        public double getStateValue() {
            switch (state) {
                case "CLOSED": return 0.0;
                case "OPEN": return 1.0;
                case "HALF_OPEN": return 2.0;
                default: return -1.0;
            }
        }
    }
    
    /**
     * Helper class for atomic long gauge
     */
    private static class AtomicLongGauge {
        private volatile long value = 0;
        
        public void set(long value) {
            this.value = value;
        }
        
        public double get() {
            return (double) value;
        }
    }
}
