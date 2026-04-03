package com.enterprise.keycloak.federation.rest;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/**
 * Request DTO for testing routing rules
 */
public class RuleTestRequest {
    
    @JsonProperty("emailDomain")
    private String emailDomain;
    
    @JsonProperty("clientId")
    private String clientId;
    
    @JsonProperty("headers")
    private Map<String, String> headers;
    
    @JsonProperty("ipAddress")
    private String ipAddress;
    
    public RuleTestRequest() {
    }
    
    public String getEmailDomain() {
        return emailDomain;
    }
    
    public void setEmailDomain(String emailDomain) {
        this.emailDomain = emailDomain;
    }
    
    public String getClientId() {
        return clientId;
    }
    
    public void setClientId(String clientId) {
        this.clientId = clientId;
    }
    
    public Map<String, String> getHeaders() {
        return headers;
    }
    
    public void setHeaders(Map<String, String> headers) {
        this.headers = headers;
    }
    
    public String getIpAddress() {
        return ipAddress;
    }
    
    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }
}
