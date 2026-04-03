/**
 * Data model package containing JPA entities, converters, and repositories
 * for the Keycloak Multi-IdP Federation Hub.
 * 
 * <h2>Entities</h2>
 * <ul>
 *   <li>{@link com.enterprise.keycloak.federation.model.entity.FederationIdPConfigEntity} - IdP configurations</li>
 *   <li>{@link com.enterprise.keycloak.federation.model.entity.FederationRoutingRuleEntity} - Routing rules</li>
 *   <li>{@link com.enterprise.keycloak.federation.model.entity.FederationEnrichmentConfigEntity} - Enrichment configurations</li>
 *   <li>{@link com.enterprise.keycloak.federation.model.entity.FederationAuditEventEntity} - Audit events</li>
 * </ul>
 * 
 * <h2>Repositories</h2>
 * <ul>
 *   <li>{@link com.enterprise.keycloak.federation.model.repository.FederationIdPConfigRepository}</li>
 *   <li>{@link com.enterprise.keycloak.federation.model.repository.FederationRoutingRuleRepository}</li>
 *   <li>{@link com.enterprise.keycloak.federation.model.repository.FederationEnrichmentConfigRepository}</li>
 *   <li>{@link com.enterprise.keycloak.federation.model.repository.FederationAuditEventRepository}</li>
 * </ul>
 * 
 * <h2>Converters</h2>
 * <ul>
 *   <li>{@link com.enterprise.keycloak.federation.model.converter.JsonConverter} - Map to JSON conversion</li>
 *   <li>{@link com.enterprise.keycloak.federation.model.converter.JsonListConverter} - List to JSON conversion</li>
 * </ul>
 */
package com.enterprise.keycloak.federation.model;
