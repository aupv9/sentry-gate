package com.enterprise.keycloak.federation.router;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Authentication context containing user and request information for routing decisions.
 * This context is extracted from the Keycloak authentication flow and used by the
 * Federation Router to determine which IdP should handle the authentication.
 */
@Data
@Builder
public class AuthenticationContext {
    
    /**
     * Normalized email domain (lowercase, trimmed).
     * Extracted from login hint or username.
     */
    private String emailDomain;
    
    /**
     * OAuth2/OIDC client identifier making the authentication request.
     */
    private String clientId;
    
    /**
     * Custom HTTP headers from the authentication request.
     * Includes headers like X-Partner, X-Tenant for partner-specific routing.
     */
    @Builder.Default
    private Map<String, String> headers = new HashMap<>();
    
    /**
     * Client IP address making the authentication request.
     */
    private String ipAddress;
    
    /**
     * Timestamp when the authentication request was initiated.
     */
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
    
    /**
     * Realm identifier for multi-tenant support.
     */
    private String realmId;
    
    /**
     * Full email address (if available).
     */
    private String email;
    
    /**
     * Username from login hint (if available).
     */
    private String username;
    
    /**
     * Partner identifier extracted from X-Partner header for B2B partner federation.
     * Used for partner-specific routing rules.
     */
    private String partnerId;
    
    /**
     * Get a specific header value.
     * 
     * @param headerName the header name (case-insensitive)
     * @return the header value or null if not present
     */
    public String getHeader(String headerName) {
        if (headers == null) {
            return null;
        }
        // Case-insensitive header lookup
        return headers.entrySet().stream()
            .filter(e -> e.getKey().equalsIgnoreCase(headerName))
            .map(Map.Entry::getValue)
            .findFirst()
            .orElse(null);
    }
    
    /**
     * Check if a specific header exists.
     * 
     * @param headerName the header name (case-insensitive)
     * @return true if the header exists
     */
    public boolean hasHeader(String headerName) {
        return getHeader(headerName) != null;
    }
}
