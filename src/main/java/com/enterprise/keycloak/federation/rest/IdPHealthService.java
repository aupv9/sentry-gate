package com.enterprise.keycloak.federation.rest;

import com.enterprise.keycloak.federation.cache.CacheProvider;
import com.enterprise.keycloak.federation.metrics.FederationMetrics;
import com.enterprise.keycloak.federation.metrics.FederationMetricsProvider;
import com.enterprise.keycloak.federation.registry.DynamicIdPRegistry;
import com.enterprise.keycloak.federation.registry.IdPConfig;
import com.enterprise.keycloak.federation.registry.IdPTestResult;
import com.enterprise.keycloak.federation.resilience.CircuitBreakerMetrics;
import com.enterprise.keycloak.federation.resilience.ResilienceProvider;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Service for computing IdP health status
 */
public class IdPHealthService {
    
    private static final Logger logger = LoggerFactory.getLogger(IdPHealthService.class);
    
    private final KeycloakSession session;
    
    public IdPHealthService(KeycloakSession session) {
        this.session = session;
    }
    
    /**
     * Get health status for all IdPs in the realm
     */
    public List<IdPHealthStatus> getAllIdPHealthStatus(RealmModel realm) {
        List<IdPHealthStatus> statusList = new ArrayList<>();
        
        DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
        List<IdPConfig> idps = registry.listIdPs(realm);
        
        for (IdPConfig idp : idps) {
            try {
                IdPHealthStatus status = getIdPHealthStatus(realm, idp.getId());
                statusList.add(status);
            } catch (Exception e) {
                logger.error("Error computing health status for IdP: {}", idp.getId(), e);
                // Add a degraded status entry
                statusList.add(IdPHealthStatus.builder()
                        .idpId(idp.getId())
                        .displayName(idp.getDisplayName())
                        .protocol(idp.getProtocol())
                        .enabled(idp.isEnabled())
                        .healthStatus("UNKNOWN")
                        .build());
            }
        }
        
        return statusList;
    }
    
    /**
     * Get health status for a specific IdP
     */
    public IdPHealthStatus getIdPHealthStatus(RealmModel realm, String idpId) {
        DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
        Optional<IdPConfig> optionalConfig = registry.getIdP(realm, idpId);
        
        if (optionalConfig.isEmpty()) {
            throw new IllegalArgumentException("IdP not found: " + idpId);
        }
        
        IdPConfig config = optionalConfig.get();
        
        // Get circuit breaker state
        String circuitBreakerState = "UNKNOWN";
        try {
            ResilienceProvider resilienceProvider = session.getProvider(ResilienceProvider.class);
            if (resilienceProvider != null) {
                circuitBreakerState = resilienceProvider.getCircuitBreakerState(idpId);
            }
        } catch (Exception e) {
            logger.warn("Could not get circuit breaker state for IdP: {}", idpId, e);
        }
        
        // Get metrics
        long totalAuthentications = 0;
        long failedAuthentications = 0;
        double errorRate = 0.0;
        Instant lastAuthenticationTime = null;
        
        try {
            FederationMetricsProvider metricsProvider = session.getProvider(FederationMetricsProvider.class);
            if (metricsProvider != null) {
                MeterRegistry meterRegistry = metricsProvider.getMeterRegistry();
                
                // Get success counter
                Counter successCounter = meterRegistry.find("keycloak.federation.idp.authentications.total")
                        .tag("realm", realm.getName())
                        .tag("idp", idpId)
                        .tag("status", "success")
                        .counter();
                
                // Get failure counter
                Counter failureCounter = meterRegistry.find("keycloak.federation.idp.authentications.total")
                        .tag("realm", realm.getName())
                        .tag("idp", idpId)
                        .tag("status", "failure")
                        .counter();
                
                if (successCounter != null) {
                    totalAuthentications += (long) successCounter.count();
                }
                
                if (failureCounter != null) {
                    failedAuthentications = (long) failureCounter.count();
                    totalAuthentications += failedAuthentications;
                }
                
                // Calculate error rate
                if (totalAuthentications > 0) {
                    errorRate = (double) failedAuthentications / totalAuthentications;
                }
                
                // Try to get last authentication time from circuit breaker metrics
                ResilienceProvider resilienceProvider = session.getProvider(ResilienceProvider.class);
                if (resilienceProvider != null) {
                    try {
                        CircuitBreakerMetrics cbMetrics = resilienceProvider.getCircuitBreakerMetrics(idpId);
                        if (cbMetrics != null && cbMetrics.getLastFailureTime() != null) {
                            lastAuthenticationTime = cbMetrics.getLastFailureTime();
                        }
                    } catch (Exception e) {
                        logger.debug("Could not get circuit breaker metrics for IdP: {}", idpId);
                    }
                }
            }
        } catch (Exception e) {
            logger.warn("Could not get metrics for IdP: {}", idpId, e);
        }
        
        // Get connectivity test result
        String connectivityTestResult = "NOT_TESTED";
        Instant lastConnectivityTest = null;
        try {
            IdPTestResult testResult = registry.testIdP(realm, idpId);
            connectivityTestResult = testResult.isSuccess() ? "SUCCESS" : "FAILURE";
            lastConnectivityTest = Instant.now();
        } catch (Exception e) {
            logger.warn("Could not test connectivity for IdP: {}", idpId, e);
            connectivityTestResult = "ERROR";
        }
        
        // Get metadata refresh status from cache
        String metadataRefreshStatus = "UNKNOWN";
        Instant lastMetadataRefresh = null;
        try {
            CacheProvider cacheProvider = session.getProvider(CacheProvider.class);
            if (cacheProvider != null) {
                String cacheKey = "idp:metadata:" + idpId;
                Optional<Object> cachedMetadata = cacheProvider.get(cacheKey, Object.class);
                if (cachedMetadata.isPresent()) {
                    metadataRefreshStatus = "CACHED";
                    lastMetadataRefresh = Instant.now(); // Approximate
                } else {
                    metadataRefreshStatus = "NOT_CACHED";
                }
            }
        } catch (Exception e) {
            logger.warn("Could not get metadata refresh status for IdP: {}", idpId, e);
        }
        
        // Determine overall health status
        String healthStatus = determineHealthStatus(
                config.isEnabled(),
                circuitBreakerState,
                errorRate,
                connectivityTestResult
        );
        
        return IdPHealthStatus.builder()
                .idpId(idpId)
                .displayName(config.getDisplayName())
                .protocol(config.getProtocol())
                .enabled(config.isEnabled())
                .circuitBreakerState(circuitBreakerState)
                .lastAuthenticationTime(lastAuthenticationTime)
                .errorRate(errorRate)
                .totalAuthentications(totalAuthentications)
                .failedAuthentications(failedAuthentications)
                .connectivityTestResult(connectivityTestResult)
                .lastConnectivityTest(lastConnectivityTest)
                .metadataRefreshStatus(metadataRefreshStatus)
                .lastMetadataRefresh(lastMetadataRefresh)
                .healthStatus(healthStatus)
                .build();
    }
    
    /**
     * Determine overall health status based on various indicators
     */
    private String determineHealthStatus(boolean enabled, String circuitBreakerState, 
                                        double errorRate, String connectivityTestResult) {
        if (!enabled) {
            return "DISABLED";
        }
        
        if ("OPEN".equals(circuitBreakerState)) {
            return "UNHEALTHY";
        }
        
        if ("FAILURE".equals(connectivityTestResult) || "ERROR".equals(connectivityTestResult)) {
            return "UNHEALTHY";
        }
        
        if ("HALF_OPEN".equals(circuitBreakerState) || errorRate > 0.1) {
            return "DEGRADED";
        }
        
        return "HEALTHY";
    }
}
