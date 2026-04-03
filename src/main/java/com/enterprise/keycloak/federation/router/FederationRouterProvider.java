package com.enterprise.keycloak.federation.router;

import org.keycloak.models.RealmModel;
import org.keycloak.provider.Provider;

import java.util.List;

/**
 * SPI for Federation Router that determines which IdP should handle authentication.
 * This provider is responsible for evaluating routing rules and selecting the appropriate IdP.
 */
public interface FederationRouterProvider extends Provider {
    
    /**
     * Select appropriate IdP based on authentication context and routing rules.
     * 
     * @param context the authentication context
     * @param realm the realm model
     * @return IdP selection result with matched rule or default IdP
     */
    IdPSelectionResult selectIdP(AuthenticationContext context, RealmModel realm);
    
    /**
     * Evaluate routing rules without executing (for testing purposes).
     * 
     * @param context the authentication context
     * @param rules the list of routing rules to evaluate
     * @return IdP selection result with matched rule or null
     */
    IdPSelectionResult evaluateRules(AuthenticationContext context, List<RoutingRule> rules);
    
    /**
     * Get the default IdP for a realm.
     * 
     * @param realm the realm model
     * @return default IdP identifier or null if not configured
     */
    String getDefaultIdP(RealmModel realm);
    
    /**
     * Load routing rules for a realm.
     * 
     * @param realm the realm model
     * @return list of routing rules
     */
    List<RoutingRule> loadRules(RealmModel realm);
}
