package com.enterprise.keycloak.federation.router;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a routing rule that determines which IdP should handle authentication.
 * Rules are evaluated in priority order (highest first) against the authentication context.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoutingRule {
    
    /**
     * Unique identifier for the rule.
     */
    private String id;
    
    /**
     * Priority of the rule (higher values evaluated first).
     */
    private int priority;
    
    /**
     * Whether the rule is enabled.
     */
    @Builder.Default
    private boolean enabled = true;
    
    /**
     * List of conditions that must be satisfied for this rule to match.
     * Conditions are combined using logical operators (AND, OR, NOT).
     */
    @Builder.Default
    private List<Condition> conditions = new ArrayList<>();
    
    /**
     * The target IdP identifier to route to if this rule matches.
     */
    private String targetIdpId;
    
    /**
     * Optional description of the rule.
     */
    private String description;
    
    /**
     * Realm this rule belongs to.
     */
    private String realmId;
    
    /**
     * Add a condition to this rule.
     * 
     * @param condition the condition to add
     * @return this rule for chaining
     */
    public RoutingRule addCondition(Condition condition) {
        if (this.conditions == null) {
            this.conditions = new ArrayList<>();
        }
        this.conditions.add(condition);
        return this;
    }
    
    /**
     * Check if this rule has any conditions.
     * 
     * @return true if the rule has conditions
     */
    public boolean hasConditions() {
        return conditions != null && !conditions.isEmpty();
    }
    
    /**
     * Get the number of conditions in this rule.
     * 
     * @return condition count
     */
    public int getConditionCount() {
        return conditions != null ? conditions.size() : 0;
    }
}
