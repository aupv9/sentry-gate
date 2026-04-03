package com.enterprise.keycloak.federation.protocol;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * User profile retrieved from IdP containing user attributes and claims.
 */
public class UserProfile {
    
    private final String userId;
    private final String username;
    private final String email;
    private final boolean emailVerified;
    private final String firstName;
    private final String lastName;
    private final List<String> groups;
    private final Map<String, Object> attributes;
    
    private UserProfile(Builder builder) {
        this.userId = builder.userId;
        this.username = builder.username;
        this.email = builder.email;
        this.emailVerified = builder.emailVerified;
        this.firstName = builder.firstName;
        this.lastName = builder.lastName;
        this.groups = builder.groups;
        this.attributes = builder.attributes != null ? new HashMap<>(builder.attributes) : new HashMap<>();
    }
    
    public String getUserId() {
        return userId;
    }
    
    public String getUsername() {
        return username;
    }
    
    public String getEmail() {
        return email;
    }
    
    public boolean isEmailVerified() {
        return emailVerified;
    }
    
    public String getFirstName() {
        return firstName;
    }
    
    public String getLastName() {
        return lastName;
    }
    
    public List<String> getGroups() {
        return groups;
    }
    
    public Map<String, Object> getAttributes() {
        return new HashMap<>(attributes);
    }
    
    public Object getAttribute(String key) {
        return attributes.get(key);
    }
    
    public static Builder builder() {
        return new Builder();
    }
    
    public static class Builder {
        private String userId;
        private String username;
        private String email;
        private boolean emailVerified;
        private String firstName;
        private String lastName;
        private List<String> groups;
        private Map<String, Object> attributes;
        
        public Builder userId(String userId) {
            this.userId = userId;
            return this;
        }
        
        public Builder username(String username) {
            this.username = username;
            return this;
        }
        
        public Builder email(String email) {
            this.email = email;
            return this;
        }
        
        public Builder emailVerified(boolean emailVerified) {
            this.emailVerified = emailVerified;
            return this;
        }
        
        public Builder firstName(String firstName) {
            this.firstName = firstName;
            return this;
        }
        
        public Builder lastName(String lastName) {
            this.lastName = lastName;
            return this;
        }
        
        public Builder groups(List<String> groups) {
            this.groups = groups;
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
        
        public UserProfile build() {
            return new UserProfile(this);
        }
    }
}
