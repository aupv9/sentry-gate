package com.enterprise.keycloak.federation.router;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request DTO for creating or updating routing rules
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoutingRuleRequest {
    
    /**
     * Unique identifier for the rule (optional for creation, auto-generated if not provided)
     */
    private String id;
    
    /**
     * Rule priority (higher values = higher priority)
     */
    private int priority;
    
    /**
     * Whether the rule is enabled
     */
    @Builder.Default
    private boolean enabled = true;
    
    /**
     * List of conditions that must be met
     */
    private List<Condition> conditions;
    
    /**
     * Target IdP identifier
     */
    private String targetIdpId;
}
