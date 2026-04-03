package com.enterprise.keycloak.federation.router;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Parser for routing rule DSL in YAML or JSON format.
 * Validates rule syntax and converts to domain models.
 */
public class RuleDslParser {
    
    private static final Logger logger = Logger.getLogger(RuleDslParser.class);
    
    private final ObjectMapper jsonMapper;
    private final ObjectMapper yamlMapper;
    
    public RuleDslParser() {
        this.jsonMapper = new ObjectMapper();
        this.yamlMapper = new ObjectMapper(new YAMLFactory());
    }
    
    /**
     * Parse routing rules from JSON string.
     * 
     * @param json the JSON string
     * @return list of routing rules
     * @throws RuleParseException if parsing fails
     */
    public List<RoutingRule> parseJson(String json) throws RuleParseException {
        try {
            JsonNode rootNode = jsonMapper.readTree(json);
            return parseRules(rootNode);
        } catch (IOException e) {
            throw new RuleParseException("Failed to parse JSON: " + e.getMessage(), e);
        }
    }
    
    /**
     * Parse routing rules from YAML string.
     * 
     * @param yaml the YAML string
     * @return list of routing rules
     * @throws RuleParseException if parsing fails
     */
    public List<RoutingRule> parseYaml(String yaml) throws RuleParseException {
        try {
            JsonNode rootNode = yamlMapper.readTree(yaml);
            return parseRules(rootNode);
        } catch (IOException e) {
            throw new RuleParseException("Failed to parse YAML: " + e.getMessage(), e);
        }
    }
    
    /**
     * Parse a single routing rule from JSON.
     * 
     * @param json the JSON string
     * @return routing rule
     * @throws RuleParseException if parsing fails
     */
    public RoutingRule parseSingleRuleJson(String json) throws RuleParseException {
        try {
            JsonNode ruleNode = jsonMapper.readTree(json);
            return parseRule(ruleNode);
        } catch (IOException e) {
            throw new RuleParseException("Failed to parse rule JSON: " + e.getMessage(), e);
        }
    }
    
    /**
     * Parse rules from JSON node.
     * 
     * @param rootNode the root JSON node
     * @return list of routing rules
     * @throws RuleParseException if parsing fails
     */
    private List<RoutingRule> parseRules(JsonNode rootNode) throws RuleParseException {
        List<RoutingRule> rules = new ArrayList<>();
        
        JsonNode rulesNode = rootNode.get("rules");
        if (rulesNode == null || !rulesNode.isArray()) {
            throw new RuleParseException("Missing or invalid 'rules' array");
        }
        
        for (JsonNode ruleNode : rulesNode) {
            RoutingRule rule = parseRule(ruleNode);
            validateRule(rule);
            rules.add(rule);
        }
        
        logger.infof("Parsed %d routing rules", rules.size());
        return rules;
    }
    
    /**
     * Parse a single rule from JSON node.
     * 
     * @param ruleNode the rule JSON node
     * @return routing rule
     * @throws RuleParseException if parsing fails
     */
    private RoutingRule parseRule(JsonNode ruleNode) throws RuleParseException {
        RoutingRule.RoutingRuleBuilder builder = RoutingRule.builder();
        
        // Parse required fields
        String id = getRequiredString(ruleNode, "id");
        builder.id(id);
        
        int priority = getRequiredInt(ruleNode, "priority");
        builder.priority(priority);
        
        // Parse optional enabled field
        boolean enabled = ruleNode.has("enabled") ? ruleNode.get("enabled").asBoolean() : true;
        builder.enabled(enabled);
        
        // Parse description
        if (ruleNode.has("description")) {
            builder.description(ruleNode.get("description").asText());
        }
        
        // Parse conditions
        JsonNode conditionsNode = ruleNode.get("conditions");
        if (conditionsNode != null && conditionsNode.isArray()) {
            List<Condition> conditions = new ArrayList<>();
            for (JsonNode conditionNode : conditionsNode) {
                Condition condition = parseCondition(conditionNode);
                conditions.add(condition);
            }
            builder.conditions(conditions);
        }
        
        // Parse action (target IdP)
        JsonNode actionNode = ruleNode.get("action");
        if (actionNode != null) {
            String targetIdpId = getRequiredString(actionNode, "targetIdpId");
            builder.targetIdpId(targetIdpId);
        } else {
            // Try direct targetIdpId field
            String targetIdpId = getRequiredString(ruleNode, "targetIdpId");
            builder.targetIdpId(targetIdpId);
        }
        
        return builder.build();
    }
    
    /**
     * Parse a condition from JSON node.
     * 
     * @param conditionNode the condition JSON node
     * @return condition
     * @throws RuleParseException if parsing fails
     */
    private Condition parseCondition(JsonNode conditionNode) throws RuleParseException {
        Condition.ConditionBuilder builder = Condition.builder();
        
        // Parse required fields
        String field = getRequiredString(conditionNode, "field");
        builder.field(field);
        
        String operator = getRequiredString(conditionNode, "operator");
        builder.operator(operator);
        
        // Validate field and operator
        try {
            Condition.FieldType.fromValue(field);
        } catch (IllegalArgumentException e) {
            throw new RuleParseException("Invalid field type: " + field, e);
        }
        
        try {
            Condition.Operator.fromValue(operator);
        } catch (IllegalArgumentException e) {
            throw new RuleParseException("Invalid operator: " + operator, e);
        }
        
        // Parse value (can be string, array, or object)
        JsonNode valueNode = conditionNode.get("value");
        if (valueNode != null) {
            if (valueNode.isArray()) {
                // Convert array to comma-separated string
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < valueNode.size(); i++) {
                    if (i > 0) sb.append(",");
                    sb.append(valueNode.get(i).asText());
                }
                builder.value(sb.toString());
            } else if (valueNode.isObject()) {
                // For complex values like time_window, serialize to JSON
                builder.value(valueNode.toString());
            } else {
                builder.value(valueNode.asText());
            }
        }
        
        // Parse optional key field (for header conditions)
        if (conditionNode.has("key")) {
            builder.key(conditionNode.get("key").asText());
        }
        
        // Parse logical operator
        if (conditionNode.has("logicalOperator")) {
            builder.logicalOperator(conditionNode.get("logicalOperator").asText());
        }
        
        return builder.build();
    }
    
    /**
     * Validate a routing rule.
     * 
     * @param rule the rule to validate
     * @throws RuleParseException if validation fails
     */
    private void validateRule(RoutingRule rule) throws RuleParseException {
        List<String> errors = new ArrayList<>();
        
        if (rule.getId() == null || rule.getId().isEmpty()) {
            errors.add("Rule ID is required");
        }
        
        if (rule.getTargetIdpId() == null || rule.getTargetIdpId().isEmpty()) {
            errors.add("Target IdP ID is required");
        }
        
        if (rule.getPriority() < 0) {
            errors.add("Priority must be non-negative");
        }
        
        if (rule.getConditions() == null || rule.getConditions().isEmpty()) {
            errors.add("At least one condition is required");
        } else {
            // Validate each condition
            for (int i = 0; i < rule.getConditions().size(); i++) {
                Condition condition = rule.getConditions().get(i);
                validateCondition(condition, i, errors);
            }
        }
        
        if (!errors.isEmpty()) {
            throw new RuleParseException("Rule validation failed for '" + rule.getId() + "': " + 
                String.join(", ", errors));
        }
    }
    
    /**
     * Validate a condition.
     * 
     * @param condition the condition to validate
     * @param index the condition index
     * @param errors list to collect errors
     */
    private void validateCondition(Condition condition, int index, List<String> errors) {
        String prefix = "Condition " + index + ": ";
        
        if (condition.getField() == null || condition.getField().isEmpty()) {
            errors.add(prefix + "field is required");
        }
        
        if (condition.getOperator() == null || condition.getOperator().isEmpty()) {
            errors.add(prefix + "operator is required");
        }
        
        // Validate header conditions have a key
        if ("header".equalsIgnoreCase(condition.getField())) {
            if (condition.getKey() == null || condition.getKey().isEmpty()) {
                errors.add(prefix + "key is required for header conditions");
            }
        }
        
        // Validate value is present for most operators
        if (condition.getValue() == null || condition.getValue().isEmpty()) {
            errors.add(prefix + "value is required");
        }
    }
    
    /**
     * Get required string field from JSON node.
     * 
     * @param node the JSON node
     * @param fieldName the field name
     * @return field value
     * @throws RuleParseException if field is missing
     */
    private String getRequiredString(JsonNode node, String fieldName) throws RuleParseException {
        JsonNode fieldNode = node.get(fieldName);
        if (fieldNode == null || fieldNode.isNull()) {
            throw new RuleParseException("Required field '" + fieldName + "' is missing");
        }
        return fieldNode.asText();
    }
    
    /**
     * Get required integer field from JSON node.
     * 
     * @param node the JSON node
     * @param fieldName the field name
     * @return field value
     * @throws RuleParseException if field is missing
     */
    private int getRequiredInt(JsonNode node, String fieldName) throws RuleParseException {
        JsonNode fieldNode = node.get(fieldName);
        if (fieldNode == null || fieldNode.isNull()) {
            throw new RuleParseException("Required field '" + fieldName + "' is missing");
        }
        if (!fieldNode.isNumber()) {
            throw new RuleParseException("Field '" + fieldName + "' must be a number");
        }
        return fieldNode.asInt();
    }
    
    /**
     * Exception thrown when rule parsing fails.
     */
    public static class RuleParseException extends Exception {
        public RuleParseException(String message) {
            super(message);
        }
        
        public RuleParseException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
