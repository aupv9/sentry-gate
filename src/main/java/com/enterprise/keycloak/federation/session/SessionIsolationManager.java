package com.enterprise.keycloak.federation.session;

import org.jboss.logging.Logger;
import org.keycloak.models.AuthenticatedClientSessionModel;
import org.keycloak.models.UserSessionModel;
import org.keycloak.sessions.AuthenticationSessionModel;

import java.util.HashMap;
import java.util.Map;

/**
 * Manages session isolation for B2B partner users.
 * Ensures partner users cannot access resources from other partners.
 */
public class SessionIsolationManager {
    
    private static final Logger logger = Logger.getLogger(SessionIsolationManager.class);
    
    // Session attribute keys
    private static final String ATTR_PARTNER_ID = "federation.partnerId";
    private static final String ATTR_PARTNER_DOMAIN = "federation.partnerDomain";
    private static final String ATTR_PARTNER_IDP = "federation.partnerIdP";
    private static final String ATTR_ISOLATION_ENABLED = "federation.isolationEnabled";
    
    /**
     * Add partner identifier to authentication session.
     * Called during authentication flow before user session is created.
     * 
     * @param authSession the authentication session
     * @param partnerId the partner identifier
     * @param partnerIdP the partner IdP identifier
     */
    public static void addPartnerToAuthSession(AuthenticationSessionModel authSession, 
                                               String partnerId, 
                                               String partnerIdP) {
        if (partnerId == null || partnerId.isEmpty()) {
            logger.debug("No partner ID provided, skipping session isolation");
            return;
        }
        
        authSession.setAuthNote(ATTR_PARTNER_ID, partnerId);
        authSession.setAuthNote(ATTR_PARTNER_IDP, partnerIdP);
        authSession.setAuthNote(ATTR_ISOLATION_ENABLED, "true");
        
        logger.debugf("Added partner '%s' to authentication session", partnerId);
    }
    
    /**
     * Add partner identifier to user session.
     * Called when user session is created after successful authentication.
     * 
     * @param userSession the user session
     * @param partnerId the partner identifier
     * @param partnerDomain the partner email domain
     * @param partnerIdP the partner IdP identifier
     */
    public static void addPartnerToUserSession(UserSessionModel userSession, 
                                               String partnerId, 
                                               String partnerDomain,
                                               String partnerIdP) {
        if (partnerId == null || partnerId.isEmpty()) {
            logger.debug("No partner ID provided, skipping session isolation");
            return;
        }
        
        userSession.setNote(ATTR_PARTNER_ID, partnerId);
        
        if (partnerDomain != null) {
            userSession.setNote(ATTR_PARTNER_DOMAIN, partnerDomain);
        }
        
        if (partnerIdP != null) {
            userSession.setNote(ATTR_PARTNER_IDP, partnerIdP);
        }
        
        userSession.setNote(ATTR_ISOLATION_ENABLED, "true");
        
        logger.infof("Added partner '%s' to user session for user: %s", 
                partnerId, userSession.getUser().getUsername());
    }
    
    /**
     * Get partner identifier from user session.
     * 
     * @param userSession the user session
     * @return partner identifier or null if not set
     */
    public static String getPartnerFromSession(UserSessionModel userSession) {
        return userSession.getNote(ATTR_PARTNER_ID);
    }
    
    /**
     * Check if session isolation is enabled for this session.
     * 
     * @param userSession the user session
     * @return true if isolation is enabled
     */
    public static boolean isIsolationEnabled(UserSessionModel userSession) {
        String enabled = userSession.getNote(ATTR_ISOLATION_ENABLED);
        return "true".equals(enabled);
    }
    
    /**
     * Validate session access for partner user.
     * Ensures the user can only access resources from their own partner.
     * 
     * @param userSession the user session
     * @param requestedPartnerId the partner ID being accessed
     * @return validation result
     */
    public static SessionValidationResult validateSessionAccess(UserSessionModel userSession, 
                                                                String requestedPartnerId) {
        // If isolation is not enabled, allow access
        if (!isIsolationEnabled(userSession)) {
            return SessionValidationResult.allowed("Session isolation not enabled");
        }
        
        // Get partner from session
        String sessionPartnerId = getPartnerFromSession(userSession);
        
        if (sessionPartnerId == null) {
            logger.warn("Session isolation enabled but no partner ID in session");
            return SessionValidationResult.denied("No partner identifier in session");
        }
        
        // If no specific partner is requested, allow (accessing own resources)
        if (requestedPartnerId == null || requestedPartnerId.isEmpty()) {
            return SessionValidationResult.allowed("Accessing own resources");
        }
        
        // Check if partner IDs match
        if (!sessionPartnerId.equals(requestedPartnerId)) {
            logger.warnf("Cross-partner access attempt: session partner '%s' tried to access partner '%s'", 
                    sessionPartnerId, requestedPartnerId);
            return SessionValidationResult.denied(
                    String.format("Cross-partner access denied: cannot access resources from partner '%s'", 
                            requestedPartnerId));
        }
        
        return SessionValidationResult.allowed("Partner access validated");
    }
    
    /**
     * Get partner-specific token claims.
     * These claims are added to tokens issued for partner users.
     * 
     * @param userSession the user session
     * @return map of partner-specific claims
     */
    public static Map<String, Object> getPartnerClaims(UserSessionModel userSession) {
        Map<String, Object> claims = new HashMap<>();
        
        String partnerId = userSession.getNote(ATTR_PARTNER_ID);
        if (partnerId != null) {
            claims.put("partner_id", partnerId);
        }
        
        String partnerDomain = userSession.getNote(ATTR_PARTNER_DOMAIN);
        if (partnerDomain != null) {
            claims.put("partner_domain", partnerDomain);
        }
        
        String partnerIdP = userSession.getNote(ATTR_PARTNER_IDP);
        if (partnerIdP != null) {
            claims.put("partner_idp", partnerIdP);
        }
        
        if (isIsolationEnabled(userSession)) {
            claims.put("partner_isolation", true);
        }
        
        return claims;
    }
    
    /**
     * Validate client session access for partner user.
     * Ensures partner users can only access clients authorized for their partner.
     * 
     * @param clientSession the client session
     * @param allowedPartners list of partners allowed to access this client
     * @return validation result
     */
    public static SessionValidationResult validateClientAccess(AuthenticatedClientSessionModel clientSession,
                                                               java.util.List<String> allowedPartners) {
        UserSessionModel userSession = clientSession.getUserSession();
        
        // If isolation is not enabled, allow access
        if (!isIsolationEnabled(userSession)) {
            return SessionValidationResult.allowed("Session isolation not enabled");
        }
        
        // Get partner from session
        String sessionPartnerId = getPartnerFromSession(userSession);
        
        if (sessionPartnerId == null) {
            logger.warn("Session isolation enabled but no partner ID in session");
            return SessionValidationResult.denied("No partner identifier in session");
        }
        
        // If no partner restrictions on client, allow access
        if (allowedPartners == null || allowedPartners.isEmpty()) {
            return SessionValidationResult.allowed("No partner restrictions on client");
        }
        
        // Check if session partner is in allowed list
        if (!allowedPartners.contains(sessionPartnerId)) {
            logger.warnf("Partner '%s' attempted to access unauthorized client '%s'", 
                    sessionPartnerId, clientSession.getClient().getClientId());
            return SessionValidationResult.denied(
                    String.format("Partner '%s' is not authorized to access this client", sessionPartnerId));
        }
        
        return SessionValidationResult.allowed("Client access authorized for partner");
    }
    
    /**
     * Remove partner information from session.
     * Called when session isolation should be disabled or session is being cleaned up.
     * 
     * @param userSession the user session
     */
    public static void removePartnerFromSession(UserSessionModel userSession) {
        userSession.removeNote(ATTR_PARTNER_ID);
        userSession.removeNote(ATTR_PARTNER_DOMAIN);
        userSession.removeNote(ATTR_PARTNER_IDP);
        userSession.removeNote(ATTR_ISOLATION_ENABLED);
        
        logger.debug("Removed partner information from session");
    }
    
    /**
     * Session validation result.
     */
    public static class SessionValidationResult {
        private final boolean allowed;
        private final String reason;
        
        private SessionValidationResult(boolean allowed, String reason) {
            this.allowed = allowed;
            this.reason = reason;
        }
        
        public static SessionValidationResult allowed(String reason) {
            return new SessionValidationResult(true, reason);
        }
        
        public static SessionValidationResult denied(String reason) {
            return new SessionValidationResult(false, reason);
        }
        
        public boolean isAllowed() {
            return allowed;
        }
        
        public boolean isDenied() {
            return !allowed;
        }
        
        public String getReason() {
            return reason;
        }
        
        @Override
        public String toString() {
            return String.format("SessionValidationResult{allowed=%s, reason='%s'}", allowed, reason);
        }
    }
}
