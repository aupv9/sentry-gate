package com.enterprise.keycloak.federation.router;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Request DTO for testing routing rules
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleTestRequest {
    
    /**
     * Email domain to test
     */
    private String emailDomain;
    
    /**
     * Client ID to test
     */
    private String clientId;
    
    /**
     * HTTP headers to test
     */
    private Map<String, String> headers;
    
    /**
     * IP address to test
     */
    private String ipAddress;
}
