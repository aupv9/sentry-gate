package com.enterprise.keycloak.federation.router;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for B2B partner-specific routing with custom headers.
 */
class PartnerRoutingTest {
    
    private RuleEvaluator ruleEvaluator;
    
    @BeforeEach
    void setUp() {
        ruleEvaluator = new RuleEvaluator();
    }
    
    @Test
    void shouldRoutePartnerUserToPartnerIdP() {
        // Given: Partner user with X-Partner header
        Map<String, String> headers = new HashMap<>();
        headers.put("X-Partner", "acme-corp");
        
        AuthenticationContext context = AuthenticationContext.builder()
                .partnerId("acme-corp")
                .emailDomain("partner.com")
                .headers(headers)
                .timestamp(LocalDateTime.now())
                .build();
        
        // Partner-specific rule with high priority
        RoutingRule partnerRule = RoutingRule.builder()
                .id("partner-acme-rule")
                .priority(100)
                .enabled(true)
                .targetIdpId("acme-partner-idp")
                .conditions(Arrays.asList(
                        Condition.builder()
                                .field("partner")
                                .operator("equals")
                                .value("acme-corp")
                                .build()
                ))
                .build();
        
        // Generic rule with lower priority
        RoutingRule genericRule = RoutingRule.builder()
                .id("generic-rule")
                .priority(50)
                .enabled(true)
                .targetIdpId("generic-idp")
                .conditions(Arrays.asList(
                        Condition.builder()
                                .field("email_domain")
                                .operator("equals")
                                .value("partner.com")
                                .build()
                ))
                .build();
        
        // When: Evaluate rules
        IdPSelectionResult result = ruleEvaluator.evaluateRules(context, 
                Arrays.asList(genericRule, partnerRule));
        
        // Then: Partner-specific rule should match due to higher priority
        assertThat(result).isNotNull();
        assertThat(result.getIdpId()).isEqualTo("acme-partner-idp");
        assertThat(result.getMatchedRule().getId()).isEqualTo("partner-acme-rule");
    }
    
    @Test
    void shouldFallbackToGenericRuleWhenNoPartnerHeader() {
        // Given: User without partner header
        AuthenticationContext context = AuthenticationContext.builder()
                .emailDomain("partner.com")
                .timestamp(LocalDateTime.now())
                .build();
        
        // Partner-specific rule
        RoutingRule partnerRule = RoutingRule.builder()
                .id("partner-rule")
                .priority(100)
                .enabled(true)
                .targetIdpId("partner-idp")
                .conditions(Arrays.asList(
                        Condition.builder()
                                .field("partner")
                                .operator("equals")
                                .value("acme-corp")
                                .build()
                ))
                .build();
        
        // Generic rule
        RoutingRule genericRule = RoutingRule.builder()
                .id("generic-rule")
                .priority(50)
                .enabled(true)
                .targetIdpId("generic-idp")
                .conditions(Arrays.asList(
                        Condition.builder()
                                .field("email_domain")
                                .operator("equals")
                                .value("partner.com")
                                .build()
                ))
                .build();
        
        // When: Evaluate rules
        IdPSelectionResult result = ruleEvaluator.evaluateRules(context, 
                Arrays.asList(partnerRule, genericRule));
        
        // Then: Generic rule should match
        assertThat(result).isNotNull();
        assertThat(result.getIdpId()).isEqualTo("generic-idp");
        assertThat(result.getMatchedRule().getId()).isEqualTo("generic-rule");
    }
    
    @Test
    void shouldSupportMultiplePartnerValues() {
        // Given: Partner user
        AuthenticationContext context = AuthenticationContext.builder()
                .partnerId("partner-b")
                .timestamp(LocalDateTime.now())
                .build();
        
        // Rule matching multiple partners
        RoutingRule rule = RoutingRule.builder()
                .id("multi-partner-rule")
                .priority(100)
                .enabled(true)
                .targetIdpId("multi-partner-idp")
                .conditions(Arrays.asList(
                        Condition.builder()
                                .field("partner")
                                .operator("in")
                                .value("partner-a,partner-b,partner-c")
                                .build()
                ))
                .build();
        
        // When: Evaluate rule
        boolean matches = ruleEvaluator.evaluateRule(context, rule);
        
        // Then: Rule should match
        assertThat(matches).isTrue();
    }
    
    @Test
    void shouldCombinePartnerAndClientConditions() {
        // Given: Partner user from specific client
        Map<String, String> headers = new HashMap<>();
        headers.put("X-Partner", "acme-corp");
        
        AuthenticationContext context = AuthenticationContext.builder()
                .partnerId("acme-corp")
                .clientId("partner-portal")
                .headers(headers)
                .timestamp(LocalDateTime.now())
                .build();
        
        // Rule with both partner and client conditions
        RoutingRule rule = RoutingRule.builder()
                .id("partner-client-rule")
                .priority(100)
                .enabled(true)
                .targetIdpId("partner-portal-idp")
                .conditions(Arrays.asList(
                        Condition.builder()
                                .field("partner")
                                .operator("equals")
                                .value("acme-corp")
                                .logicalOperator("AND")
                                .build(),
                        Condition.builder()
                                .field("client_id")
                                .operator("equals")
                                .value("partner-portal")
                                .build()
                ))
                .build();
        
        // When: Evaluate rule
        boolean matches = ruleEvaluator.evaluateRule(context, rule);
        
        // Then: Rule should match
        assertThat(matches).isTrue();
    }
    
    @Test
    void shouldNotMatchWhenPartnerMismatch() {
        // Given: Different partner
        AuthenticationContext context = AuthenticationContext.builder()
                .partnerId("different-partner")
                .timestamp(LocalDateTime.now())
                .build();
        
        // Rule for specific partner
        RoutingRule rule = RoutingRule.builder()
                .id("partner-rule")
                .priority(100)
                .enabled(true)
                .targetIdpId("partner-idp")
                .conditions(Arrays.asList(
                        Condition.builder()
                                .field("partner")
                                .operator("equals")
                                .value("acme-corp")
                                .build()
                ))
                .build();
        
        // When: Evaluate rule
        boolean matches = ruleEvaluator.evaluateRule(context, rule);
        
        // Then: Rule should not match
        assertThat(matches).isFalse();
    }
    
    @Test
    void shouldSupportPartnerRegexMatching() {
        // Given: Partner with specific naming pattern
        AuthenticationContext context = AuthenticationContext.builder()
                .partnerId("partner-prod-001")
                .timestamp(LocalDateTime.now())
                .build();
        
        // Rule with regex pattern
        RoutingRule rule = RoutingRule.builder()
                .id("partner-regex-rule")
                .priority(100)
                .enabled(true)
                .targetIdpId("partner-idp")
                .conditions(Arrays.asList(
                        Condition.builder()
                                .field("partner")
                                .operator("matches")
                                .value("partner-prod-\\d+")
                                .build()
                ))
                .build();
        
        // When: Evaluate rule
        boolean matches = ruleEvaluator.evaluateRule(context, rule);
        
        // Then: Rule should match
        assertThat(matches).isTrue();
    }
}
