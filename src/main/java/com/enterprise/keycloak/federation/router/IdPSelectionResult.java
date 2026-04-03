package com.enterprise.keycloak.federation.router;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Result of IdP selection process containing the selected IdP and reasoning.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IdPSelectionResult {
    
    /**
     * The selected IdP identifier.
     */
    private String idpId;
    
    /**
     * Human-readable reason for the selection.
     */
    private String reason;
    
    /**
     * The routing rule that matched (if any).
     */
    private RoutingRule matchedRule;
    
    /**
     * Whether this is the default IdP (no rule matched).
     */
    @Builder.Default
    private boolean isDefault = false;
    
    /**
     * Whether the selection was successful.
     */
    @Builder.Default
    private boolean success = true;
    
    /**
     * Error message if selection failed.
     */
    private String errorMessage;
    
    /**
     * Create a successful result with a matched rule.
     * 
     * @param idpId the selected IdP ID
     * @param rule the matched rule
     * @return selection result
     */
    public static IdPSelectionResult withRule(String idpId, RoutingRule rule) {
        return IdPSelectionResult.builder()
            .idpId(idpId)
            .matchedRule(rule)
            .reason(String.format("Matched rule '%s' (priority: %d)", rule.getId(), rule.getPriority()))
            .success(true)
            .isDefault(false)
            .build();
    }
    
    /**
     * Create a result for default IdP selection.
     * 
     * @param idpId the default IdP ID
     * @return selection result
     */
    public static IdPSelectionResult withDefault(String idpId) {
        return IdPSelectionResult.builder()
            .idpId(idpId)
            .reason("No matching rule found, using default IdP")
            .success(true)
            .isDefault(true)
            .build();
    }
    
    /**
     * Create a failed result.
     * 
     * @param errorMessage the error message
     * @return selection result
     */
    public static IdPSelectionResult failed(String errorMessage) {
        return IdPSelectionResult.builder()
            .success(false)
            .errorMessage(errorMessage)
            .reason("Selection failed: " + errorMessage)
            .build();
    }
}
