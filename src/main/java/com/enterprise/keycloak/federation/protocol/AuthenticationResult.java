package com.enterprise.keycloak.federation.protocol;

import java.util.HashMap;
import java.util.Map;

/**
 * Result of authentication attempt against an IdP.
 * Contains success status, user identifier, attributes, and tokens.
 */
public class AuthenticationResult {
    
    private final boolean success;
    private final String userId;
    private final Map<String, Object> attributes;
    private final String accessToken;
    private final String idToken;
    private final String refreshToken;
    private final String errorMessage;
    
    private AuthenticationResult(Builder builder) {
        this.success = builder.success;
        this.userId = builder.userId;
        this.attributes = builder.attributes != null ? new HashMap<>(builder.attributes) : new HashMap<>();
        this.accessToken = builder.accessToken;
        this.idToken = builder.idToken;
        this.refreshToken = builder.refreshToken;
        this.errorMessage = builder.errorMessage;
    }
    
    public boolean isSuccess() {
        return success;
    }
    
    public String getUserId() {
        return userId;
    }
    
    public Map<String, Object> getAttributes() {
        return new HashMap<>(attributes);
    }
    
    public String getAccessToken() {
        return accessToken;
    }
    
    public String getIdToken() {
        return idToken;
    }
    
    public String getRefreshToken() {
        return refreshToken;
    }
    
    public String getErrorMessage() {
        return errorMessage;
    }
    
    public static Builder builder() {
        return new Builder();
    }
    
    public static class Builder {
        private boolean success;
        private String userId;
        private Map<String, Object> attributes;
        private String accessToken;
        private String idToken;
        private String refreshToken;
        private String errorMessage;
        
        public Builder success(boolean success) {
            this.success = success;
            return this;
        }
        
        public Builder userId(String userId) {
            this.userId = userId;
            return this;
        }
        
        public Builder attributes(Map<String, Object> attributes) {
            this.attributes = attributes;
            return this;
        }
        
        public Builder attribute(String key, Object value) {
            if (this.attributes == null) {
                this.attributes = new HashMap<>();
            }
            this.attributes.put(key, value);
            return this;
        }
        
        public Builder accessToken(String accessToken) {
            this.accessToken = accessToken;
            return this;
        }
        
        public Builder idToken(String idToken) {
            this.idToken = idToken;
            return this;
        }
        
        public Builder refreshToken(String refreshToken) {
            this.refreshToken = refreshToken;
            return this;
        }
        
        public Builder errorMessage(String errorMessage) {
            this.errorMessage = errorMessage;
            return this;
        }
        
        public AuthenticationResult build() {
            return new AuthenticationResult(this);
        }
    }
}
