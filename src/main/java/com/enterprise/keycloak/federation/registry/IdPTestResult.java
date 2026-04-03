package com.enterprise.keycloak.federation.registry;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Result of IdP connectivity test
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IdPTestResult {
    
    /**
     * Whether the test was successful
     */
    private boolean success;
    
    /**
     * Test message (success or error details)
     */
    private String message;
    
    /**
     * Response time in milliseconds
     */
    private Long responseTimeMs;
    
    /**
     * Timestamp of the test
     */
    private Instant timestamp;
    
    /**
     * Additional test details
     */
    private String details;
}
