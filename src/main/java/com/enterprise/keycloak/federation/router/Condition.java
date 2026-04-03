package com.enterprise.keycloak.federation.router;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Represents a single condition in a routing rule.
 * Conditions are evaluated against the authentication context to determine IdP selection.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Condition {
    
    /**
     * The field to evaluate (e.g., email_domain, client_id, header, ip_range, time_window).
     */
    private String field;
    
    /**
     * The operator to apply (e.g., equals, contains, in, matches, between).
     */
    private String operator;
    
    /**
     * The value to compare against.
     * Can be a single value or comma-separated list for 'in' operator.
     */
    private String value;
    
    /**
     * Additional key for header-based conditions (e.g., X-Partner).
     */
    private String key;
    
    /**
     * Logical operator for combining with next condition (AND, OR, NOT).
     * Default is AND if not specified.
     */
    @Builder.Default
    private String logicalOperator = "AND";
    
    /**
     * Supported condition field types.
     */
    public enum FieldType {
        EMAIL_DOMAIN("email_domain"),
        CLIENT_ID("client_id"),
        HEADER("header"),
        IP_RANGE("ip_range"),
        TIME_WINDOW("time_window"),
        PARTNER("partner");
        
        private final String value;
        
        FieldType(String value) {
            this.value = value;
        }
        
        public String getValue() {
            return value;
        }
        
        public static FieldType fromValue(String value) {
            for (FieldType type : values()) {
                if (type.value.equalsIgnoreCase(value)) {
                    return type;
                }
            }
            throw new IllegalArgumentException("Unknown field type: " + value);
        }
    }
    
    /**
     * Supported operators for condition evaluation.
     */
    public enum Operator {
        EQUALS("equals"),
        CONTAINS("contains"),
        IN("in"),
        MATCHES("matches"),
        BETWEEN("between");
        
        private final String value;
        
        Operator(String value) {
            this.value = value;
        }
        
        public String getValue() {
            return value;
        }
        
        public static Operator fromValue(String value) {
            for (Operator op : values()) {
                if (op.value.equalsIgnoreCase(value)) {
                    return op;
                }
            }
            throw new IllegalArgumentException("Unknown operator: " + value);
        }
    }
    
    /**
     * Logical operators for combining conditions.
     */
    public enum LogicalOperator {
        AND("AND"),
        OR("OR"),
        NOT("NOT");
        
        private final String value;
        
        LogicalOperator(String value) {
            this.value = value;
        }
        
        public String getValue() {
            return value;
        }
        
        public static LogicalOperator fromValue(String value) {
            for (LogicalOperator op : values()) {
                if (op.value.equalsIgnoreCase(value)) {
                    return op;
                }
            }
            return AND; // Default to AND
        }
    }
}
