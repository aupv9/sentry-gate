package com.enterprise.keycloak.federation.router;

import org.jboss.logging.Logger;
import org.keycloak.authentication.AuthenticationFlowContext;
import org.keycloak.http.HttpRequest;
import org.keycloak.models.ClientModel;
import org.keycloak.sessions.AuthenticationSessionModel;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Parser that extracts authentication context from Keycloak's AuthenticationFlowContext.
 * Responsible for normalizing and extracting relevant information for routing decisions.
 */
public class ContextParser {
    
    private static final Logger logger = Logger.getLogger(ContextParser.class);
    
    // Custom header names for partner-specific routing
    private static final String HEADER_PARTNER = "X-Partner";
    private static final String HEADER_TENANT = "X-Tenant";
    private static final String HEADER_FORWARDED_FOR = "X-Forwarded-For";
    
    /**
     * Parse authentication context from Keycloak authentication flow.
     * 
     * @param flowContext the Keycloak authentication flow context
     * @return parsed authentication context
     */
    public AuthenticationContext parse(AuthenticationFlowContext flowContext) {
        logger.debugf("Parsing authentication context for realm: %s", flowContext.getRealm().getName());
        
        AuthenticationContext.AuthenticationContextBuilder builder = AuthenticationContext.builder();
        
        // Extract realm information
        builder.realmId(flowContext.getRealm().getId());
        
        // Extract client information
        ClientModel client = flowContext.getAuthenticationSession().getClient();
        if (client != null) {
            builder.clientId(client.getClientId());
            logger.debugf("Client ID: %s", client.getClientId());
        }
        
        // Extract email and username from authentication session
        AuthenticationSessionModel authSession = flowContext.getAuthenticationSession();
        String loginHint = authSession.getClientNote("login_hint");
        String username = authSession.getAuthNote("username");
        
        String email = extractEmail(loginHint, username);
        if (email != null) {
            builder.email(email);
            String emailDomain = extractAndNormalizeEmailDomain(email);
            builder.emailDomain(emailDomain);
            logger.debugf("Email: %s, Domain: %s", email, emailDomain);
        }
        
        if (username != null) {
            builder.username(username);
        }
        
        // Extract HTTP headers
        HttpRequest httpRequest = flowContext.getHttpRequest();
        Map<String, String> headers = extractCustomHeaders(httpRequest);
        builder.headers(headers);
        
        // Extract partner ID from X-Partner header for B2B partner federation
        String partnerId = headers.get(HEADER_PARTNER);
        if (partnerId != null) {
            builder.partnerId(partnerId);
            logger.debugf("Partner ID: %s", partnerId);
        }
        
        // Extract IP address
        String ipAddress = extractIpAddress(httpRequest);
        builder.ipAddress(ipAddress);
        logger.debugf("IP Address: %s", ipAddress);
        
        // Set timestamp
        builder.timestamp(LocalDateTime.now());
        
        AuthenticationContext context = builder.build();
        logger.debugf("Authentication context parsed successfully: %s", context);
        
        return context;
    }
    
    /**
     * Extract email from login hint or username.
     * 
     * @param loginHint the login hint from OAuth2/OIDC request
     * @param username the username from authentication session
     * @return email address or null
     */
    private String extractEmail(String loginHint, String username) {
        // Try login hint first (OAuth2/OIDC parameter)
        if (loginHint != null && isValidEmail(loginHint)) {
            return loginHint.trim();
        }
        
        // Try username if it looks like an email
        if (username != null && isValidEmail(username)) {
            return username.trim();
        }
        
        return null;
    }
    
    /**
     * Extract and normalize email domain from email address.
     * Normalization: lowercase, trim whitespace.
     * 
     * @param email the email address
     * @return normalized email domain or null
     */
    private String extractAndNormalizeEmailDomain(String email) {
        if (email == null || email.isEmpty()) {
            return null;
        }
        
        int atIndex = email.lastIndexOf('@');
        if (atIndex < 0 || atIndex == email.length() - 1) {
            return null;
        }
        
        String domain = email.substring(atIndex + 1);
        return normalizeDomain(domain);
    }
    
    /**
     * Normalize domain: lowercase and trim whitespace.
     * 
     * @param domain the domain to normalize
     * @return normalized domain
     */
    private String normalizeDomain(String domain) {
        if (domain == null) {
            return null;
        }
        return domain.trim().toLowerCase();
    }
    
    /**
     * Basic email validation.
     * 
     * @param email the email to validate
     * @return true if email format is valid
     */
    private boolean isValidEmail(String email) {
        if (email == null || email.isEmpty()) {
            return false;
        }
        // Simple validation: contains @ and has characters before and after
        int atIndex = email.indexOf('@');
        return atIndex > 0 && atIndex < email.length() - 1;
    }
    
    /**
     * Extract custom headers from HTTP request for routing decisions.
     * 
     * @param httpRequest the HTTP request
     * @return map of custom headers
     */
    private Map<String, String> extractCustomHeaders(HttpRequest httpRequest) {
        Map<String, String> headers = new HashMap<>();
        
        if (httpRequest == null) {
            return headers;
        }
        
        // Extract partner header
        String partner = getHeader(httpRequest, HEADER_PARTNER);
        if (partner != null) {
            headers.put(HEADER_PARTNER, partner);
            logger.debugf("Partner header: %s", partner);
        }
        
        // Extract tenant header
        String tenant = getHeader(httpRequest, HEADER_TENANT);
        if (tenant != null) {
            headers.put(HEADER_TENANT, tenant);
            logger.debugf("Tenant header: %s", tenant);
        }
        
        return headers;
    }
    
    /**
     * Extract IP address from HTTP request, considering X-Forwarded-For header.
     * 
     * @param httpRequest the HTTP request
     * @return IP address
     */
    private String extractIpAddress(HttpRequest httpRequest) {
        if (httpRequest == null) {
            return null;
        }
        
        // Check X-Forwarded-For header first (for proxied requests)
        String forwardedFor = getHeader(httpRequest, HEADER_FORWARDED_FOR);
        if (forwardedFor != null && !forwardedFor.isEmpty()) {
            // X-Forwarded-For can contain multiple IPs, take the first one
            String[] ips = forwardedFor.split(",");
            if (ips.length > 0) {
                return ips[0].trim();
            }
        }
        
        // Fall back to remote address from headers or connection
        String remoteAddr = getHeader(httpRequest, "X-Real-IP");
        if (remoteAddr == null) {
            remoteAddr = getHeader(httpRequest, "Remote-Addr");
        }
        return remoteAddr != null ? remoteAddr : "unknown";
    }
    
    /**
     * Get header value from HTTP request (case-insensitive).
     * 
     * @param httpRequest the HTTP request
     * @param headerName the header name
     * @return header value or null
     */
    private String getHeader(HttpRequest httpRequest, String headerName) {
        try {
            return httpRequest.getHttpHeaders().getHeaderString(headerName);
        } catch (Exception e) {
            logger.warnf(e, "Failed to extract header: %s", headerName);
            return null;
        }
    }
}
