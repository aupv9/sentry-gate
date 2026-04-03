/**
 * Token Mapper and Claim Enricher Package
 * 
 * Transforms IdP attributes and enriches tokens with external data:
 * - Token Mapper: Maps IdP-specific attributes to Keycloak user model
 * - Claim Enricher: Invokes external APIs for additional user data
 * - Enrichment Configuration: Manages enrichment rules and mappings
 * - Async Enrichment: Parallel API calls with timeout handling
 */
package com.enterprise.keycloak.federation.enricher;
