package com.enterprise.keycloak.federation.registry;

import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

/**
 * Exception thrown when IdP configuration validation fails
 */
@Getter
public class ValidationException extends Exception {
    
    private final List<ValidationError> errors;
    
    public ValidationException(String message) {
        super(message);
        this.errors = new ArrayList<>();
    }
    
    public ValidationException(String message, List<ValidationError> errors) {
        super(message);
        this.errors = errors;
    }
    
    public ValidationException(List<ValidationError> errors) {
        super("Validation failed with " + errors.size() + " error(s)");
        this.errors = errors;
    }
    
    /**
     * Validation error details
     */
    @Getter
    public static class ValidationError {
        private final String field;
        private final String error;
        private final String value;
        
        public ValidationError(String field, String error) {
            this.field = field;
            this.error = error;
            this.value = null;
        }
        
        public ValidationError(String field, String error, String value) {
            this.field = field;
            this.error = error;
            this.value = value;
        }
    }
}
