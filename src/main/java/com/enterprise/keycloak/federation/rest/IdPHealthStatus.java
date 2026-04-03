package com.enterprise.keycloak.federation.rest;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

/**
 * DTO representing the health status of an IdP
 */
public class IdPHealthStatus {
    
    @JsonProperty("idpId")
    private String idpId;
    
    @JsonProperty("displayName")
    private String displayName;
    
    @JsonProperty("protocol")
    private String protocol;
    
    @JsonProperty("enabled")
    private boolean enabled;
    
    @JsonProperty("circuitBreakerState")
    private String circuitBreakerState;
    
    @JsonProperty("lastAuthenticationTime")
    private Instant lastAuthenticationTime;
    
    @JsonProperty("errorRate")
    private double errorRate;
    
    @JsonProperty("totalAuthentications")
    private long totalAuthentications;
    
    @JsonProperty("failedAuthentications")
    private long failedAuthentications;
    
    @JsonProperty("connectivityTestResult")
    private String connectivityTestResult;
    
    @JsonProperty("lastConnectivityTest")
    private Instant lastConnectivityTest;
    
    @JsonProperty("metadataRefreshStatus")
    private String metadataRefreshStatus;
    
    @JsonProperty("lastMetadataRefresh")
    private Instant lastMetadataRefresh;
    
    @JsonProperty("healthStatus")
    private String healthStatus; // HEALTHY, DEGRADED, UNHEALTHY
    
    public IdPHealthStatus() {
    }
    
    public static Builder builder() {
        return new Builder();
    }
    
    // Getters and setters
    
    public String getIdpId() {
        return idpId;
    }
    
    public void setIdpId(String idpId) {
        this.idpId = idpId;
    }
    
    public String getDisplayName() {
        return displayName;
    }
    
    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }
    
    public String getProtocol() {
        return protocol;
    }
    
    public void setProtocol(String protocol) {
        this.protocol = protocol;
    }
    
    public boolean isEnabled() {
        return enabled;
    }
    
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
    
    public String getCircuitBreakerState() {
        return circuitBreakerState;
    }
    
    public void setCircuitBreakerState(String circuitBreakerState) {
        this.circuitBreakerState = circuitBreakerState;
    }
    
    public Instant getLastAuthenticationTime() {
        return lastAuthenticationTime;
    }
    
    public void setLastAuthenticationTime(Instant lastAuthenticationTime) {
        this.lastAuthenticationTime = lastAuthenticationTime;
    }
    
    public double getErrorRate() {
        return errorRate;
    }
    
    public void setErrorRate(double errorRate) {
        this.errorRate = errorRate;
    }
    
    public long getTotalAuthentications() {
        return totalAuthentications;
    }
    
    public void setTotalAuthentications(long totalAuthentications) {
        this.totalAuthentications = totalAuthentications;
    }
    
    public long getFailedAuthentications() {
        return failedAuthentications;
    }
    
    public void setFailedAuthentications(long failedAuthentications) {
        this.failedAuthentications = failedAuthentications;
    }
    
    public String getConnectivityTestResult() {
        return connectivityTestResult;
    }
    
    public void setConnectivityTestResult(String connectivityTestResult) {
        this.connectivityTestResult = connectivityTestResult;
    }
    
    public Instant getLastConnectivityTest() {
        return lastConnectivityTest;
    }
    
    public void setLastConnectivityTest(Instant lastConnectivityTest) {
        this.lastConnectivityTest = lastConnectivityTest;
    }
    
    public String getMetadataRefreshStatus() {
        return metadataRefreshStatus;
    }
    
    public void setMetadataRefreshStatus(String metadataRefreshStatus) {
        this.metadataRefreshStatus = metadataRefreshStatus;
    }
    
    public Instant getLastMetadataRefresh() {
        return lastMetadataRefresh;
    }
    
    public void setLastMetadataRefresh(Instant lastMetadataRefresh) {
        this.lastMetadataRefresh = lastMetadataRefresh;
    }
    
    public String getHealthStatus() {
        return healthStatus;
    }
    
    public void setHealthStatus(String healthStatus) {
        this.healthStatus = healthStatus;
    }
    
    public static class Builder {
        private final IdPHealthStatus status = new IdPHealthStatus();
        
        public Builder idpId(String idpId) {
            status.idpId = idpId;
            return this;
        }
        
        public Builder displayName(String displayName) {
            status.displayName = displayName;
            return this;
        }
        
        public Builder protocol(String protocol) {
            status.protocol = protocol;
            return this;
        }
        
        public Builder enabled(boolean enabled) {
            status.enabled = enabled;
            return this;
        }
        
        public Builder circuitBreakerState(String circuitBreakerState) {
            status.circuitBreakerState = circuitBreakerState;
            return this;
        }
        
        public Builder lastAuthenticationTime(Instant lastAuthenticationTime) {
            status.lastAuthenticationTime = lastAuthenticationTime;
            return this;
        }
        
        public Builder errorRate(double errorRate) {
            status.errorRate = errorRate;
            return this;
        }
        
        public Builder totalAuthentications(long totalAuthentications) {
            status.totalAuthentications = totalAuthentications;
            return this;
        }
        
        public Builder failedAuthentications(long failedAuthentications) {
            status.failedAuthentications = failedAuthentications;
            return this;
        }
        
        public Builder connectivityTestResult(String connectivityTestResult) {
            status.connectivityTestResult = connectivityTestResult;
            return this;
        }
        
        public Builder lastConnectivityTest(Instant lastConnectivityTest) {
            status.lastConnectivityTest = lastConnectivityTest;
            return this;
        }
        
        public Builder metadataRefreshStatus(String metadataRefreshStatus) {
            status.metadataRefreshStatus = metadataRefreshStatus;
            return this;
        }
        
        public Builder lastMetadataRefresh(Instant lastMetadataRefresh) {
            status.lastMetadataRefresh = lastMetadataRefresh;
            return this;
        }
        
        public Builder healthStatus(String healthStatus) {
            status.healthStatus = healthStatus;
            return this;
        }
        
        public IdPHealthStatus build() {
            return status;
        }
    }
}
