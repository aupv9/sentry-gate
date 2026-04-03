/**
 * Federation Router Package
 * 
 * Contains components for intelligent IdP selection based on authentication context:
 * - Context Parser: Extracts user context from authentication requests
 * - Policy Engine: Evaluates routing rules and policies
 * - Rule Evaluator: Matches conditions against authentication context
 * - Federation Router Provider: Core SPI implementation for IdP selection
 */
package com.enterprise.keycloak.federation.router;
