package com.enterprise.keycloak.federation.router;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response DTO for routing rule test results
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleTestResponse {
    
    /**
     * Selected IdP identifier
     */
    private String selectedIdpId;
    
    /**
     * Matched routing rule (if any)
     */
    private RoutingRule matchedRule;
    
    /**
     * Reason for the selection
     */
    private String reason;
    
    /**
     * Whether a default IdP was used
     */
    private boolean isDefault;
}
