package com.enterprise.keycloak.federation.router;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jboss.logging.Logger;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

/**
 * Evaluates routing rules against authentication context to determine IdP selection.
 * Supports multiple condition types and logical operators.
 */
public class RuleEvaluator {
    
    private static final Logger logger = Logger.getLogger(RuleEvaluator.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    /**
     * Evaluate rules against authentication context and return the first matching rule.
     * Rules are evaluated in priority order (highest priority first).
     * 
     * @param context the authentication context
     * @param rules the list of routing rules
     * @return selection result with matched rule or null if no match
     */
    public IdPSelectionResult evaluateRules(AuthenticationContext context, List<RoutingRule> rules) {
        logger.debugf("Evaluating %d rules for context: %s", rules.size(), context);
        
        if (rules == null || rules.isEmpty()) {
            logger.warn("No rules to evaluate");
            return null;
        }
        
        // Sort rules by priority (highest first)
        List<RoutingRule> sortedRules = rules.stream()
            .filter(RoutingRule::isEnabled)
            .sorted(Comparator.comparingInt(RoutingRule::getPriority).reversed())
            .collect(Collectors.toList());
        
        logger.debugf("Evaluating %d enabled rules in priority order", sortedRules.size());
        
        // Evaluate each rule
        for (RoutingRule rule : sortedRules) {
            logger.debugf("Evaluating rule: %s (priority: %d)", rule.getId(), rule.getPriority());
            
            if (evaluateRule(context, rule)) {
                logger.infof("Rule matched: %s -> IdP: %s", rule.getId(), rule.getTargetIdpId());
                return IdPSelectionResult.withRule(rule.getTargetIdpId(), rule);
            }
        }
        
        logger.debug("No rules matched");
        return null;
    }
    
    /**
     * Evaluate a single rule against authentication context.
     * 
     * @param context the authentication context
     * @param rule the routing rule
     * @return true if the rule matches
     */
    public boolean evaluateRule(AuthenticationContext context, RoutingRule rule) {
        if (!rule.isEnabled()) {
            logger.debugf("Rule %s is disabled", rule.getId());
            return false;
        }
        
        if (!rule.hasConditions()) {
            logger.warnf("Rule %s has no conditions", rule.getId());
            return false;
        }
        
        return evaluateConditions(context, rule.getConditions());
    }
    
    /**
     * Evaluate a list of conditions with logical operators.
     * 
     * @param context the authentication context
     * @param conditions the list of conditions
     * @return true if all conditions are satisfied
     */
    private boolean evaluateConditions(AuthenticationContext context, List<Condition> conditions) {
        if (conditions == null || conditions.isEmpty()) {
            return false;
        }
        
        boolean result = true;
        boolean previousResult = true;
        String previousOperator = "AND";
        
        for (int i = 0; i < conditions.size(); i++) {
            Condition condition = conditions.get(i);
            boolean conditionResult = evaluateCondition(context, condition);
            
            logger.debugf("Condition %d: field=%s, operator=%s, value=%s -> %s", 
                i, condition.getField(), condition.getOperator(), condition.getValue(), conditionResult);
            
            // Apply logical operator from previous condition
            if (i == 0) {
                result = conditionResult;
            } else {
                result = applyLogicalOperator(result, conditionResult, previousOperator);
            }
            
            previousResult = conditionResult;
            previousOperator = condition.getLogicalOperator() != null ? 
                condition.getLogicalOperator() : "AND";
        }
        
        return result;
    }
    
    /**
     * Apply logical operator to combine condition results.
     * 
     * @param leftResult the left operand result
     * @param rightResult the right operand result
     * @param operator the logical operator (AND, OR, NOT)
     * @return combined result
     */
    private boolean applyLogicalOperator(boolean leftResult, boolean rightResult, String operator) {
        Condition.LogicalOperator logicalOp = Condition.LogicalOperator.fromValue(operator);
        
        switch (logicalOp) {
            case AND:
                return leftResult && rightResult;
            case OR:
                return leftResult || rightResult;
            case NOT:
                return leftResult && !rightResult;
            default:
                return leftResult && rightResult; // Default to AND
        }
    }
    
    /**
     * Evaluate a single condition against authentication context.
     * 
     * @param context the authentication context
     * @param condition the condition
     * @return true if the condition is satisfied
     */
    private boolean evaluateCondition(AuthenticationContext context, Condition condition) {
        try {
            Condition.FieldType fieldType = Condition.FieldType.fromValue(condition.getField());
            
            switch (fieldType) {
                case EMAIL_DOMAIN:
                    return evaluateEmailDomain(context, condition);
                case CLIENT_ID:
                    return evaluateClientId(context, condition);
                case HEADER:
                    return evaluateHeader(context, condition);
                case IP_RANGE:
                    return evaluateIpRange(context, condition);
                case TIME_WINDOW:
                    return evaluateTimeWindow(context, condition);
                case PARTNER:
                    return evaluatePartner(context, condition);
                default:
                    logger.warnf("Unknown field type: %s", condition.getField());
                    return false;
            }
        } catch (Exception e) {
            logger.errorf(e, "Error evaluating condition: %s", condition);
            return false;
        }
    }
    
    /**
     * Evaluate email domain condition.
     */
    private boolean evaluateEmailDomain(AuthenticationContext context, Condition condition) {
        String emailDomain = context.getEmailDomain();
        if (emailDomain == null) {
            return false;
        }
        
        return evaluateStringCondition(emailDomain, condition);
    }
    
    /**
     * Evaluate client ID condition.
     */
    private boolean evaluateClientId(AuthenticationContext context, Condition condition) {
        String clientId = context.getClientId();
        if (clientId == null) {
            return false;
        }
        
        return evaluateStringCondition(clientId, condition);
    }
    
    /**
     * Evaluate header condition.
     */
    private boolean evaluateHeader(AuthenticationContext context, Condition condition) {
        String headerKey = condition.getKey();
        if (headerKey == null) {
            logger.warn("Header condition missing key");
            return false;
        }
        
        String headerValue = context.getHeader(headerKey);
        if (headerValue == null) {
            return false;
        }
        
        return evaluateStringCondition(headerValue, condition);
    }
    
    /**
     * Evaluate partner condition for B2B partner federation.
     * Partner-specific rules have priority routing for partner users.
     */
    private boolean evaluatePartner(AuthenticationContext context, Condition condition) {
        String partnerId = context.getPartnerId();
        if (partnerId == null) {
            return false;
        }
        
        return evaluateStringCondition(partnerId, condition);
    }
    
    /**
     * Evaluate IP range condition.
     */
    private boolean evaluateIpRange(AuthenticationContext context, Condition condition) {
        String ipAddress = context.getIpAddress();
        if (ipAddress == null) {
            return false;
        }
        
        // For simplicity, support exact match and CIDR notation
        Condition.Operator operator = Condition.Operator.fromValue(condition.getOperator());
        
        switch (operator) {
            case EQUALS:
                return ipAddress.equals(condition.getValue());
            case IN:
                // Check if IP is in list
                String[] ipList = condition.getValue().split(",");
                return Arrays.stream(ipList)
                    .map(String::trim)
                    .anyMatch(ip -> ip.equals(ipAddress));
            case CONTAINS:
                // Simple prefix match for CIDR-like matching
                return ipAddress.startsWith(condition.getValue());
            default:
                logger.warnf("Unsupported operator for IP range: %s", operator);
                return false;
        }
    }
    
    /**
     * Evaluate time window condition.
     */
    private boolean evaluateTimeWindow(AuthenticationContext context, Condition condition) {
        try {
            // Parse time window from JSON value
            JsonNode timeWindow = objectMapper.readTree(condition.getValue());
            String startStr = timeWindow.get("start").asText();
            String endStr = timeWindow.get("end").asText();
            
            LocalTime start = LocalTime.parse(startStr, DateTimeFormatter.ofPattern("HH:mm"));
            LocalTime end = LocalTime.parse(endStr, DateTimeFormatter.ofPattern("HH:mm"));
            LocalTime now = context.getTimestamp().toLocalTime();
            
            // Handle time windows that cross midnight
            if (start.isBefore(end)) {
                return !now.isBefore(start) && !now.isAfter(end);
            } else {
                return !now.isBefore(start) || !now.isAfter(end);
            }
        } catch (Exception e) {
            logger.errorf(e, "Error parsing time window: %s", condition.getValue());
            return false;
        }
    }
    
    /**
     * Evaluate string-based condition with various operators.
     */
    private boolean evaluateStringCondition(String actualValue, Condition condition) {
        String expectedValue = condition.getValue();
        if (expectedValue == null) {
            return false;
        }
        
        Condition.Operator operator = Condition.Operator.fromValue(condition.getOperator());
        
        switch (operator) {
            case EQUALS:
                return actualValue.equalsIgnoreCase(expectedValue);
                
            case CONTAINS:
                return actualValue.toLowerCase().contains(expectedValue.toLowerCase());
                
            case IN:
                // Split comma-separated values
                String[] values = expectedValue.split(",");
                return Arrays.stream(values)
                    .map(String::trim)
                    .anyMatch(v -> v.equalsIgnoreCase(actualValue));
                
            case MATCHES:
                // Regex matching
                try {
                    Pattern pattern = Pattern.compile(expectedValue);
                    return pattern.matcher(actualValue).matches();
                } catch (PatternSyntaxException e) {
                    logger.errorf(e, "Invalid regex pattern: %s", expectedValue);
                    return false;
                }
                
            case BETWEEN:
                // String comparison (alphabetical)
                try {
                    String[] range = expectedValue.split(",");
                    if (range.length != 2) {
                        logger.warnf("Invalid range format: %s", expectedValue);
                        return false;
                    }
                    String min = range[0].trim();
                    String max = range[1].trim();
                    return actualValue.compareTo(min) >= 0 && actualValue.compareTo(max) <= 0;
                } catch (Exception e) {
                    logger.errorf(e, "Error evaluating between condition: %s", expectedValue);
                    return false;
                }
                
            default:
                logger.warnf("Unsupported operator: %s", operator);
                return false;
        }
    }
}
