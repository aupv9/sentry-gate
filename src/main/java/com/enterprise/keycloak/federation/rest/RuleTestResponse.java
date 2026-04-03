package com.enterprise.keycloak.federation.rest;

import com.enterprise.keycloak.federation.router.RoutingRule;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response DTO for routing rule test results
 */
public class RuleTestResponse {
    
    @JsonProperty("selectedIdpId")
    private String selectedIdpId;
    
    @JsonProperty("matchedRule")
    private RoutingRule matchedRule;
    
    @JsonProperty("reason")
    private String reason;
    
    @JsonProperty("isDefault")
    private boolean isDefault;
    
    public RuleTestResponse() {
    }
    
    public static Builder builder() {
        return new Builder();
    }
    
    public String getSelectedIdpId() {
        return selectedIdpId;
    }
    
    public void setSelectedIdpId(String selectedIdpId) {
        this.selectedIdpId = selectedIdpId;
    }
    
    public RoutingRule getMatchedRule() {
        return matchedRule;
    }
    
    public void setMatchedRule(RoutingRule matchedRule) {
        this.matchedRule = matchedRule;
    }
    
    public String getReason() {
        return reason;
    }
    
    public void setReason(String reason) {
        this.reason = reason;
    }
    
    public boolean isDefault() {
        return isDefault;
    }
    
    public void setDefault(boolean isDefault) {
        this.isDefault = isDefault;
    }
    
    public static class Builder {
        private final RuleTestResponse response = new RuleTestResponse();
        
        public Builder selectedIdpId(String selectedIdpId) {
            response.selectedIdpId = selectedIdpId;
            return this;
        }
        
        public Builder matchedRule(RoutingRule matchedRule) {
            response.matchedRule = matchedRule;
            return this;
        }
        
        public Builder reason(String reason) {
            response.reason = reason;
            return this;
        }
        
        public Builder isDefault(boolean isDefault) {
            response.isDefault = isDefault;
            return this;
        }
        
        public RuleTestResponse build() {
            return response;
        }
    }
}
