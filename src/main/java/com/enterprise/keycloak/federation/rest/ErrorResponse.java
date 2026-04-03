package com.enterprise.keycloak.federation.rest;

import com.enterprise.keycloak.federation.registry.ValidationException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Standard error response for REST API
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErrorResponse {
    
    /**
     * Error code
     */
    private String error;
    
    /**
     * Human-readable error message
     */
    private String message;
    
    /**
     * Detailed validation errors
     */
    private List<ValidationErrorDetail> details;
    
    /**
     * Create error response from ValidationException
     */
    public static ErrorResponse fromValidationException(ValidationException ex) {
        List<ValidationErrorDetail> details = ex.getErrors().stream()
            .map(e -> new ValidationErrorDetail(e.getField(), e.getError(), e.getValue()))
            .collect(Collectors.toList());
        
        return ErrorResponse.builder()
            .error("VALIDATION_ERROR")
            .message(ex.getMessage())
            .details(details)
            .build();
    }
    
    /**
     * Create generic error response
     */
    public static ErrorResponse of(String error, String message) {
        return ErrorResponse.builder()
            .error(error)
            .message(message)
            .build();
    }
    
    /**
     * Validation error detail
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ValidationErrorDetail {
        private String field;
        private String error;
        private String value;
    }
}
