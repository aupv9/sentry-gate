package com.enterprise.keycloak.federation.router;

import com.enterprise.keycloak.federation.model.entity.FederationRoutingRuleEntity;
import com.enterprise.keycloak.federation.model.repository.FederationRoutingRuleRepository;
import jakarta.persistence.EntityManager;
import org.jboss.logging.Logger;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Default implementation of FederationRouterProvider.
 * Uses database-stored routing rules and evaluates them against authentication context.
 */
public class DefaultFederationRouterProvider implements FederationRouterProvider {
    
    private static final Logger logger = Logger.getLogger(DefaultFederationRouterProvider.class);
    private static final String DEFAULT_IDP_ATTRIBUTE = "federationDefaultIdP";
    
    private final KeycloakSession session;
    private final RuleEvaluator ruleEvaluator;
    private final FederationRoutingRuleRepository ruleRepository;
    
    public DefaultFederationRouterProvider(KeycloakSession session) {
        this.session = session;
        this.ruleEvaluator = new RuleEvaluator();
        EntityManager em = session.getProvider(org.keycloak.connections.jpa.JpaConnectionProvider.class).getEntityManager();
        this.ruleRepository = new FederationRoutingRuleRepository(em);
    }
    
    @Override
    public IdPSelectionResult selectIdP(AuthenticationContext context, RealmModel realm) {
        logger.infof("Selecting IdP for realm: %s, email domain: %s, client: %s", 
            realm.getName(), context.getEmailDomain(), context.getClientId());
        
        try {
            // Load routing rules for the realm
            List<RoutingRule> rules = loadRules(realm);
            
            if (rules.isEmpty()) {
                logger.warnf("No routing rules found for realm: %s", realm.getName());
                return selectDefaultIdP(realm);
            }
            
            // Evaluate rules
            IdPSelectionResult result = evaluateRules(context, rules);
            
            if (result != null && result.isSuccess()) {
                logger.infof("IdP selected: %s (reason: %s)", result.getIdpId(), result.getReason());
                return result;
            }
            
            // No rule matched, use default
            logger.infof("No rule matched, using default IdP for realm: %s", realm.getName());
            return selectDefaultIdP(realm);
            
        } catch (Exception e) {
            logger.errorf(e, "Error selecting IdP for realm: %s", realm.getName());
            
            // Fallback to default IdP on error
            try {
                return selectDefaultIdP(realm);
            } catch (Exception fallbackError) {
                logger.errorf(fallbackError, "Failed to select default IdP");
                return IdPSelectionResult.failed("Failed to select IdP: " + e.getMessage());
            }
        }
    }
    
    @Override
    public IdPSelectionResult evaluateRules(AuthenticationContext context, List<RoutingRule> rules) {
        if (rules == null || rules.isEmpty()) {
            return null;
        }
        
        return ruleEvaluator.evaluateRules(context, rules);
    }
    
    @Override
    public String getDefaultIdP(RealmModel realm) {
        // Try to get default IdP from realm attributes
        String defaultIdP = realm.getAttribute(DEFAULT_IDP_ATTRIBUTE);
        
        if (defaultIdP != null && !defaultIdP.isEmpty()) {
            logger.debugf("Default IdP from realm attribute: %s", defaultIdP);
            return defaultIdP;
        }
        
        // Fallback: get first enabled IdP in the realm
        defaultIdP = realm.getIdentityProvidersStream()
            .filter(idp -> idp.isEnabled())
            .findFirst()
            .map(idp -> idp.getAlias())
            .orElse(null);
        
        if (defaultIdP != null) {
            logger.debugf("Default IdP from first enabled: %s", defaultIdP);
        } else {
            logger.warnf("No default IdP found for realm: %s", realm.getName());
        }
        
        return defaultIdP;
    }
    
    @Override
    public List<RoutingRule> loadRules(RealmModel realm) {
        try {
            // Load rules from database
            List<FederationRoutingRuleEntity> entities = 
                ruleRepository.findByRealmAndEnabledOrderByPriorityDesc(realm.getId(), true);
            
            logger.debugf("Loaded %d routing rules for realm: %s", entities.size(), realm.getName());
            
            // Convert entities to domain models
            return entities.stream()
                .map(this::convertToRoutingRule)
                .collect(Collectors.toList());
                
        } catch (Exception e) {
            logger.errorf(e, "Error loading routing rules for realm: %s", realm.getName());
            return new ArrayList<>();
        }
    }
    
    /**
     * Select default IdP for the realm.
     */
    private IdPSelectionResult selectDefaultIdP(RealmModel realm) {
        String defaultIdP = getDefaultIdP(realm);
        
        if (defaultIdP == null) {
            return IdPSelectionResult.failed("No default IdP configured for realm: " + realm.getName());
        }
        
        return IdPSelectionResult.withDefault(defaultIdP);
    }
    
    /**
     * Convert database entity to domain model.
     */
    private RoutingRule convertToRoutingRule(FederationRoutingRuleEntity entity) {
        RoutingRule.RoutingRuleBuilder builder = RoutingRule.builder()
            .id(entity.getId())
            .priority(entity.getPriority())
            .enabled(entity.isEnabled())
            .targetIdpId(entity.getTargetIdpId())
            .realmId(entity.getRealmId());
        
        // Parse conditions from JSON
        if (entity.getConditions() != null && !entity.getConditions().isEmpty()) {
            List<Condition> conditions = parseConditionsFromMaps(entity.getConditions());
            builder.conditions(conditions);
        }
        
        return builder.build();
    }
    
    /**
     * Parse conditions from Map list to Condition objects
     */
    private List<Condition> parseConditionsFromMaps(List<Map<String, Object>> conditionMaps) {
        return conditionMaps.stream()
            .map(map -> Condition.builder()
                .field((String) map.get("field"))
                .operator((String) map.get("operator"))
                .value((String) map.get("value"))
                .key((String) map.get("key"))
                .logicalOperator((String) map.getOrDefault("logicalOperator", "AND"))
                .build())
            .collect(java.util.stream.Collectors.toList());
    }
    
    /**
     * Parse conditions from JSON stored in database.
     */
    private List<Condition> parseConditions(List<Object> conditionsData) {
        List<Condition> conditions = new ArrayList<>();
        
        try {
            RuleDslParser parser = new RuleDslParser();
            
            // Convert conditions data to JSON and parse
            for (Object conditionData : conditionsData) {
                if (conditionData instanceof java.util.Map) {
                    @SuppressWarnings("unchecked")
                    java.util.Map<String, Object> conditionMap = (java.util.Map<String, Object>) conditionData;
                    
                    Condition condition = Condition.builder()
                        .field((String) conditionMap.get("field"))
                        .operator((String) conditionMap.get("operator"))
                        .value((String) conditionMap.get("value"))
                        .key((String) conditionMap.get("key"))
                        .logicalOperator((String) conditionMap.getOrDefault("logicalOperator", "AND"))
                        .build();
                    
                    conditions.add(condition);
                }
            }
        } catch (Exception e) {
            logger.errorf(e, "Error parsing conditions from database");
        }
        
        return conditions;
    }
    
    @Override
    public void close() {
        // Cleanup resources if needed
    }
}
