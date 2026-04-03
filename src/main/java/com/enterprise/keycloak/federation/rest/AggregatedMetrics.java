package com.enterprise.keycloak.federation.rest;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/**
 * DTO representing aggregated federation metrics
 */
public class AggregatedMetrics {
    
    @JsonProperty("authenticationsByIdp")
    private Map<String, Long> authenticationsByIdp;
    
    @JsonProperty("routingDecisionLatency")
    private LatencyPercentiles routingDecisionLatency;
    
    @JsonProperty("idpLatency")
    private Map<String, LatencyPercentiles> idpLatency;
    
    @JsonProperty("cacheHitRatio")
    private double cacheHitRatio;
    
    @JsonProperty("cacheHits")
    private long cacheHits;
    
    @JsonProperty("cacheMisses")
    private long cacheMisses;
    
    @JsonProperty("circuitBreakerStates")
    private Map<String, String> circuitBreakerStates;
    
    @JsonProperty("enrichmentStatistics")
    private Map<String, EnrichmentStats> enrichmentStatistics;
    
    @JsonProperty("totalRoutingDecisions")
    private long totalRoutingDecisions;
    
    @JsonProperty("routingErrors")
    private long routingErrors;
    
    public AggregatedMetrics() {
    }
    
    public static Builder builder() {
        return new Builder();
    }
    
    // Getters and setters
    
    public Map<String, Long> getAuthenticationsByIdp() {
        return authenticationsByIdp;
    }
    
    public void setAuthenticationsByIdp(Map<String, Long> authenticationsByIdp) {
        this.authenticationsByIdp = authenticationsByIdp;
    }
    
    public LatencyPercentiles getRoutingDecisionLatency() {
        return routingDecisionLatency;
    }
    
    public void setRoutingDecisionLatency(LatencyPercentiles routingDecisionLatency) {
        this.routingDecisionLatency = routingDecisionLatency;
    }
    
    public Map<String, LatencyPercentiles> getIdpLatency() {
        return idpLatency;
    }
    
    public void setIdpLatency(Map<String, LatencyPercentiles> idpLatency) {
        this.idpLatency = idpLatency;
    }
    
    public double getCacheHitRatio() {
        return cacheHitRatio;
    }
    
    public void setCacheHitRatio(double cacheHitRatio) {
        this.cacheHitRatio = cacheHitRatio;
    }
    
    public long getCacheHits() {
        return cacheHits;
    }
    
    public void setCacheHits(long cacheHits) {
        this.cacheHits = cacheHits;
    }
    
    public long getCacheMisses() {
        return cacheMisses;
    }
    
    public void setCacheMisses(long cacheMisses) {
        this.cacheMisses = cacheMisses;
    }
    
    public Map<String, String> getCircuitBreakerStates() {
        return circuitBreakerStates;
    }
    
    public void setCircuitBreakerStates(Map<String, String> circuitBreakerStates) {
        this.circuitBreakerStates = circuitBreakerStates;
    }
    
    public Map<String, EnrichmentStats> getEnrichmentStatistics() {
        return enrichmentStatistics;
    }
    
    public void setEnrichmentStatistics(Map<String, EnrichmentStats> enrichmentStatistics) {
        this.enrichmentStatistics = enrichmentStatistics;
    }
    
    public long getTotalRoutingDecisions() {
        return totalRoutingDecisions;
    }
    
    public void setTotalRoutingDecisions(long totalRoutingDecisions) {
        this.totalRoutingDecisions = totalRoutingDecisions;
    }
    
    public long getRoutingErrors() {
        return routingErrors;
    }
    
    public void setRoutingErrors(long routingErrors) {
        this.routingErrors = routingErrors;
    }
    
    /**
     * Latency percentiles
     */
    public static class LatencyPercentiles {
        @JsonProperty("p50")
        private double p50;
        
        @JsonProperty("p95")
        private double p95;
        
        @JsonProperty("p99")
        private double p99;
        
        @JsonProperty("mean")
        private double mean;
        
        @JsonProperty("max")
        private double max;
        
        public LatencyPercentiles() {
        }
        
        public LatencyPercentiles(double p50, double p95, double p99, double mean, double max) {
            this.p50 = p50;
            this.p95 = p95;
            this.p99 = p99;
            this.mean = mean;
            this.max = max;
        }
        
        public double getP50() {
            return p50;
        }
        
        public void setP50(double p50) {
            this.p50 = p50;
        }
        
        public double getP95() {
            return p95;
        }
        
        public void setP95(double p95) {
            this.p95 = p95;
        }
        
        public double getP99() {
            return p99;
        }
        
        public void setP99(double p99) {
            this.p99 = p99;
        }
        
        public double getMean() {
            return mean;
        }
        
        public void setMean(double mean) {
            this.mean = mean;
        }
        
        public double getMax() {
            return max;
        }
        
        public void setMax(double max) {
            this.max = max;
        }
    }
    
    /**
     * Enrichment statistics
     */
    public static class EnrichmentStats {
        @JsonProperty("totalCalls")
        private long totalCalls;
        
        @JsonProperty("successfulCalls")
        private long successfulCalls;
        
        @JsonProperty("failedCalls")
        private long failedCalls;
        
        @JsonProperty("latency")
        private LatencyPercentiles latency;
        
        public EnrichmentStats() {
        }
        
        public EnrichmentStats(long totalCalls, long successfulCalls, long failedCalls, LatencyPercentiles latency) {
            this.totalCalls = totalCalls;
            this.successfulCalls = successfulCalls;
            this.failedCalls = failedCalls;
            this.latency = latency;
        }
        
        public long getTotalCalls() {
            return totalCalls;
        }
        
        public void setTotalCalls(long totalCalls) {
            this.totalCalls = totalCalls;
        }
        
        public long getSuccessfulCalls() {
            return successfulCalls;
        }
        
        public void setSuccessfulCalls(long successfulCalls) {
            this.successfulCalls = successfulCalls;
        }
        
        public long getFailedCalls() {
            return failedCalls;
        }
        
        public void setFailedCalls(long failedCalls) {
            this.failedCalls = failedCalls;
        }
        
        public LatencyPercentiles getLatency() {
            return latency;
        }
        
        public void setLatency(LatencyPercentiles latency) {
            this.latency = latency;
        }
    }
    
    public static class Builder {
        private final AggregatedMetrics metrics = new AggregatedMetrics();
        
        public Builder authenticationsByIdp(Map<String, Long> authenticationsByIdp) {
            metrics.authenticationsByIdp = authenticationsByIdp;
            return this;
        }
        
        public Builder routingDecisionLatency(LatencyPercentiles routingDecisionLatency) {
            metrics.routingDecisionLatency = routingDecisionLatency;
            return this;
        }
        
        public Builder idpLatency(Map<String, LatencyPercentiles> idpLatency) {
            metrics.idpLatency = idpLatency;
            return this;
        }
        
        public Builder cacheHitRatio(double cacheHitRatio) {
            metrics.cacheHitRatio = cacheHitRatio;
            return this;
        }
        
        public Builder cacheHits(long cacheHits) {
            metrics.cacheHits = cacheHits;
            return this;
        }
        
        public Builder cacheMisses(long cacheMisses) {
            metrics.cacheMisses = cacheMisses;
            return this;
        }
        
        public Builder circuitBreakerStates(Map<String, String> circuitBreakerStates) {
            metrics.circuitBreakerStates = circuitBreakerStates;
            return this;
        }
        
        public Builder enrichmentStatistics(Map<String, EnrichmentStats> enrichmentStatistics) {
            metrics.enrichmentStatistics = enrichmentStatistics;
            return this;
        }
        
        public Builder totalRoutingDecisions(long totalRoutingDecisions) {
            metrics.totalRoutingDecisions = totalRoutingDecisions;
            return this;
        }
        
        public Builder routingErrors(long routingErrors) {
            metrics.routingErrors = routingErrors;
            return this;
        }
        
        public AggregatedMetrics build() {
            return metrics;
        }
    }
}
