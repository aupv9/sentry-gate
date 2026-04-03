package com.enterprise.keycloak.federation.resilience;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Duration;

/**
 * Configuration for circuit breaker, retry, and timeout settings
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResilienceConfig {
    
    // Circuit Breaker Configuration
    @Builder.Default
    private int failureRateThreshold = 50; // Percentage
    
    @Builder.Default
    private int slowCallRateThreshold = 100; // Percentage
    
    @Builder.Default
    private Duration slowCallDurationThreshold = Duration.ofSeconds(5);
    
    @Builder.Default
    private int minimumNumberOfCalls = 5;
    
    @Builder.Default
    private int slidingWindowSize = 10;
    
    @Builder.Default
    private Duration waitDurationInOpenState = Duration.ofSeconds(30);
    
    @Builder.Default
    private int permittedNumberOfCallsInHalfOpenState = 2;
    
    // Retry Configuration
    @Builder.Default
    private int maxRetryAttempts = 3;
    
    @Builder.Default
    private Duration retryWaitDuration = Duration.ofMillis(500);
    
    @Builder.Default
    private double retryBackoffMultiplier = 2.0;
    
    // Timeout Configuration
    @Builder.Default
    private Duration timeoutDuration = Duration.ofSeconds(30);
    
    /**
     * Create default configuration for IdP communication
     */
    public static ResilienceConfig defaultIdPConfig() {
        return ResilienceConfig.builder()
                .failureRateThreshold(50)
                .minimumNumberOfCalls(5)
                .slidingWindowSize(10)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .permittedNumberOfCallsInHalfOpenState(2)
                .maxRetryAttempts(3)
                .retryWaitDuration(Duration.ofMillis(500))
                .timeoutDuration(Duration.ofSeconds(30))
                .build();
    }
    
    /**
     * Create default configuration for enrichment APIs
     */
    public static ResilienceConfig defaultEnrichmentConfig() {
        return ResilienceConfig.builder()
                .failureRateThreshold(50)
                .minimumNumberOfCalls(3)
                .slidingWindowSize(5)
                .waitDurationInOpenState(Duration.ofSeconds(15))
                .permittedNumberOfCallsInHalfOpenState(2)
                .maxRetryAttempts(2)
                .retryWaitDuration(Duration.ofMillis(300))
                .timeoutDuration(Duration.ofSeconds(3))
                .build();
    }
}
