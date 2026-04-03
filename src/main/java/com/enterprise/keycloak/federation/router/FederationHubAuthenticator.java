package com.enterprise.keycloak.federation.router;

import org.jboss.logging.Logger;
import org.keycloak.authentication.AuthenticationFlowContext;
import org.keycloak.authentication.Authenticator;
import org.keycloak.models.IdentityProviderModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.sessions.AuthenticationSessionModel;

import jakarta.ws.rs.core.Response;

/**
 * Custom authenticator that intercepts the authentication flow and routes users
 * to the appropriate IdP based on routing rules.
 * 
 * This authenticator hooks into the authentication flow before IdP selection
 * and delegates to FederationRouterProvider for intelligent routing decisions.
 */
public class FederationHubAuthenticator implements Authenticator {
    
    private static final Logger logger = Logger.getLogger(FederationHubAuthenticator.class);
    private static final String FEDERATION_IDP_HINT = "kc_idp_hint";
    
    @Override
    public void authenticate(AuthenticationFlowContext context) {
        logger.debugf("Federation Hub Authenticator invoked for realm: %s", context.getRealm().getName());
        
        try {
            // Parse authentication context
            ContextParser parser = new ContextParser();
            AuthenticationContext authContext = parser.parse(context);
            
            logger.debugf("Parsed authentication context: email=%s, domain=%s, client=%s", 
                authContext.getEmail(), authContext.getEmailDomain(), authContext.getClientId());
            
            // Get Federation Router Provider
            // Create provider directly since custom SPIs may not be auto-discovered
            FederationRouterProvider routerProvider = null;
            try {
                routerProvider = new DefaultFederationRouterProvider(context.getSession());
                logger.debugf("FederationRouterProvider created successfully");
            } catch (Exception e) {
                logger.errorf(e, "Failed to create FederationRouterProvider");
                context.attempted();
                return;
            }
            
            if (routerProvider == null) {
                logger.error("FederationRouterProvider not available");
                context.attempted();
                return;
            }
            
            // Select IdP based on routing rules
            IdPSelectionResult result = routerProvider.selectIdP(authContext, context.getRealm());
            
            if (result == null || !result.isSuccess()) {
                logger.errorf("IdP selection failed: %s", 
                    result != null ? result.getErrorMessage() : "null result");
                context.attempted();
                return;
            }
            
            String selectedIdpId = result.getIdpId();
            logger.infof("Selected IdP: %s (reason: %s)", selectedIdpId, result.getReason());
            
            // Store selection result in authentication session for audit
            AuthenticationSessionModel authSession = context.getAuthenticationSession();
            authSession.setAuthNote("federation.selectedIdp", selectedIdpId);
            authSession.setAuthNote("federation.selectionReason", result.getReason());
            authSession.setAuthNote("federation.isDefault", String.valueOf(result.isDefault()));
            
            if (result.getMatchedRule() != null) {
                authSession.setAuthNote("federation.matchedRuleId", result.getMatchedRule().getId());
            }
            
            // Add partner information to session for B2B partner isolation
            if (authContext.getPartnerId() != null) {
                com.enterprise.keycloak.federation.session.SessionIsolationManager.addPartnerToAuthSession(
                        authSession, 
                        authContext.getPartnerId(), 
                        selectedIdpId);
                logger.debugf("Added partner '%s' to authentication session", authContext.getPartnerId());
            }
            
            // Redirect to selected IdP
            redirectToIdP(context, selectedIdpId);
            
        } catch (Exception e) {
            logger.errorf(e, "Error in Federation Hub Authenticator");
            context.attempted();
        }
    }
    
    /**
     * Redirect user to the selected IdP.
     */
    private void redirectToIdP(AuthenticationFlowContext context, String idpAlias) {
        // Verify IdP exists and is enabled
        IdentityProviderModel idp = context.getRealm().getIdentityProviderByAlias(idpAlias);
        
        if (idp == null) {
            logger.errorf("IdP not found: %s", idpAlias);
            context.attempted();
            return;
        }
        
        if (!idp.isEnabled()) {
            logger.errorf("IdP is disabled: %s", idpAlias);
            context.attempted();
            return;
        }
        
        // Set IdP hint in authentication session
        AuthenticationSessionModel authSession = context.getAuthenticationSession();
        authSession.setClientNote(FEDERATION_IDP_HINT, idpAlias);
        
        logger.infof("Redirecting to IdP: %s", idpAlias);
        
        // Trigger IdP redirect
        // The actual redirect is handled by Keycloak's identity provider redirector
        context.attempted();
    }
    
    @Override
    public void action(AuthenticationFlowContext context) {
        // Handle callback from IdP
        logger.debugf("Federation Hub Authenticator action for realm: %s", context.getRealm().getName());
        context.success();
    }
    
    @Override
    public boolean requiresUser() {
        return false;
    }
    
    @Override
    public boolean configuredFor(KeycloakSession session, RealmModel realm, UserModel user) {
        return true;
    }
    
    @Override
    public void setRequiredActions(KeycloakSession session, RealmModel realm, UserModel user) {
        // No required actions
    }
    
    @Override
    public void close() {
        // Cleanup if needed
    }
}
