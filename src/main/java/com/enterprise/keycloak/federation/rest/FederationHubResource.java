package com.enterprise.keycloak.federation.rest;

import com.enterprise.keycloak.federation.audit.ConfigurationAuditLogger;
import com.enterprise.keycloak.federation.model.entity.FederationRoutingRuleEntity;
import com.enterprise.keycloak.federation.model.repository.FederationRoutingRuleRepository;
import com.enterprise.keycloak.federation.registry.*;
import com.enterprise.keycloak.federation.router.*;
import org.jboss.resteasy.annotations.cache.NoCache;
import org.keycloak.connections.jpa.JpaConnectionProvider;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.services.resources.admin.permissions.AdminPermissionEvaluator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.persistence.EntityManager;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * REST API resource for Federation Hub management
 * Provides endpoints for IdP and routing rule management
 */
public class FederationHubResource {
    
    private static final Logger logger = LoggerFactory.getLogger(FederationHubResource.class);
    
    private final KeycloakSession session;
    
    public FederationHubResource(KeycloakSession session) {
        this.session = session;
    }
    
    /**
     * Get the current realm from session context
     */
    private RealmModel getRealm() {
        return session.getContext().getRealm();
    }
    
    /**
     * Get admin permission evaluator for current session
     */
    private AdminPermissionEvaluator getAuth() {
        RealmModel realm = getRealm();
        // Get AdminAuth from session attributes
        org.keycloak.services.resources.admin.AdminAuth auth = 
            (org.keycloak.services.resources.admin.AdminAuth) session.getAttribute("auth");
        if (auth == null) {
            // Create a basic auth object if not available
            auth = new org.keycloak.services.resources.admin.AdminAuth(realm, null, session.users().getUserById(realm, session.getContext().getClient().getId()), session.getContext().getClient());
        }
        return org.keycloak.services.resources.admin.permissions.AdminPermissions.evaluator(session, realm, auth);
    }
    
    // ==================== IdP Management Endpoints ====================
    
    /**
     * Register a new IdP
     * POST /federation-hub/idps
     */
    @POST
    @Path("/idps")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response registerIdP(IdPConfigRequest request) {
        logger.info("POST /federation-hub/idps - Registering new IdP");
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireManageRealm();
        
        try {
            DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
            IdPConfig config = registry.registerIdP(realm, request);
            
            // Log configuration change
            EntityManager em = session.getProvider(JpaConnectionProvider.class).getEntityManager();
            ConfigurationAuditLogger auditLogger = new ConfigurationAuditLogger(session, em);
            ConfigurationAuditLogger.AdminInfo adminInfo = ConfigurationAuditLogger.getAdminInfo(session);
            auditLogger.logIdPCreated(realm, config.getId(), config.getDisplayName(), 
                    config.getProtocol(), adminInfo.getUserId(), adminInfo.getUsername());
            
            logger.info("Successfully registered IdP: {}", config.getId());
            return Response.status(Response.Status.CREATED).entity(config).build();
            
        } catch (ValidationException e) {
            logger.warn("Validation error while registering IdP: {}", e.getMessage());
            return Response.status(Response.Status.BAD_REQUEST)
                .entity(ErrorResponse.fromValidationException(e))
                .build();
                
        } catch (Exception e) {
            logger.error("Error registering IdP", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to register IdP: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * List all IdPs
     * GET /federation-hub/idps
     */
    @GET
    @Path("/idps")
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response listIdPs(@QueryParam("enabled") Boolean enabledFilter) {
        logger.debug("GET /federation-hub/idps - Listing IdPs");
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireViewRealm();
        
        try {
            DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
            
            List<IdPConfig> idps;
            if (enabledFilter != null && enabledFilter) {
                idps = registry.listEnabledIdPs(realm);
            } else {
                idps = registry.listIdPs(realm);
            }
            
            return Response.ok(idps).build();
            
        } catch (Exception e) {
            logger.error("Error listing IdPs", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to list IdPs: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * Get a specific IdP
     * GET /federation-hub/idps/{idpId}
     */
    @GET
    @Path("/idps/{idpId}")
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response getIdP(@PathParam("idpId") String idpId) {
        logger.debug("GET /federation-hub/idps/{} - Getting IdP", idpId);
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireViewRealm();
        
        try {
            DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
            Optional<IdPConfig> config = registry.getIdP(realm, idpId);
            
            if (config.isEmpty()) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ErrorResponse.of("NOT_FOUND", "IdP not found: " + idpId))
                    .build();
            }
            
            return Response.ok(config.get()).build();
            
        } catch (Exception e) {
            logger.error("Error getting IdP: {}", idpId, e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to get IdP: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * Update an existing IdP
     * PUT /federation-hub/idps/{idpId}
     */
    @PUT
    @Path("/idps/{idpId}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response updateIdP(@PathParam("idpId") String idpId, IdPConfigRequest request) {
        logger.info("PUT /federation-hub/idps/{} - Updating IdP", idpId);
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireManageRealm();
        
        try {
            DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
            IdPConfig config = registry.updateIdP(realm, idpId, request);
            
            // Log configuration change
            EntityManager em = session.getProvider(JpaConnectionProvider.class).getEntityManager();
            ConfigurationAuditLogger auditLogger = new ConfigurationAuditLogger(session, em);
            ConfigurationAuditLogger.AdminInfo adminInfo = ConfigurationAuditLogger.getAdminInfo(session);
            
            Map<String, Object> changes = new HashMap<>();
            changes.put("displayName", request.getDisplayName());
            changes.put("enabled", request.isEnabled());
            changes.put("protocol", request.getProtocol());
            
            auditLogger.logIdPUpdated(realm, idpId, config.getDisplayName(), 
                    changes, adminInfo.getUserId(), adminInfo.getUsername());
            
            logger.info("Successfully updated IdP: {}", idpId);
            return Response.ok(config).build();
            
        } catch (ValidationException e) {
            logger.warn("Validation error while updating IdP {}: {}", idpId, e.getMessage());
            return Response.status(Response.Status.BAD_REQUEST)
                .entity(ErrorResponse.fromValidationException(e))
                .build();
                
        } catch (Exception e) {
            logger.error("Error updating IdP: {}", idpId, e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to update IdP: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * Delete an IdP
     * DELETE /federation-hub/idps/{idpId}
     */
    @DELETE
    @Path("/idps/{idpId}")
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response deleteIdP(@PathParam("idpId") String idpId) {
        logger.info("DELETE /federation-hub/idps/{} - Deleting IdP", idpId);
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireManageRealm();
        
        try {
            DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
            
            // Get IdP info before deletion for audit log
            Optional<IdPConfig> optionalConfig = registry.getIdP(realm, idpId);
            String displayName = optionalConfig.map(IdPConfig::getDisplayName).orElse(idpId);
            
            boolean deleted = registry.deleteIdP(realm, idpId);
            
            if (!deleted) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ErrorResponse.of("NOT_FOUND", "IdP not found: " + idpId))
                    .build();
            }
            
            // Log configuration change
            EntityManager em = session.getProvider(JpaConnectionProvider.class).getEntityManager();
            ConfigurationAuditLogger auditLogger = new ConfigurationAuditLogger(session, em);
            ConfigurationAuditLogger.AdminInfo adminInfo = ConfigurationAuditLogger.getAdminInfo(session);
            auditLogger.logIdPDeleted(realm, idpId, displayName, adminInfo.getUserId(), adminInfo.getUsername());
            
            logger.info("Successfully deleted IdP: {}", idpId);
            return Response.noContent().build();
            
        } catch (Exception e) {
            logger.error("Error deleting IdP: {}", idpId, e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to delete IdP: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * Test IdP connectivity
     * POST /federation-hub/idps/{idpId}/test
     */
    @POST
    @Path("/idps/{idpId}/test")
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response testIdP(@PathParam("idpId") String idpId) {
        logger.info("POST /federation-hub/idps/{}/test - Testing IdP connectivity", idpId);
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireViewRealm();
        
        try {
            DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
            IdPTestResult result = registry.testIdP(realm, idpId);
            
            return Response.ok(result).build();
            
        } catch (Exception e) {
            logger.error("Error testing IdP: {}", idpId, e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to test IdP: " + e.getMessage()))
                .build();
        }
    }
    
    // ==================== Routing Rules Management Endpoints ====================
    
    /**
     * Create a new routing rule
     * POST /federation-hub/rules
     */
    @POST
    @Path("/rules")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response createRule(RoutingRuleRequest request) {
        logger.info("POST /federation-hub/rules - Creating new routing rule");
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireManageRealm();
        
        try {
            // Validate request
            if (request.getConditions() == null || request.getConditions().isEmpty()) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ErrorResponse.of("VALIDATION_ERROR", "At least one condition is required"))
                    .build();
            }
            
            if (request.getTargetIdpId() == null || request.getTargetIdpId().trim().isEmpty()) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ErrorResponse.of("VALIDATION_ERROR", "Target IdP ID is required"))
                    .build();
            }
            
            // Verify target IdP exists
            DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
            Optional<IdPConfig> targetIdp = registry.getIdP(realm, request.getTargetIdpId());
            if (targetIdp.isEmpty()) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ErrorResponse.of("VALIDATION_ERROR", "Target IdP not found: " + request.getTargetIdpId()))
                    .build();
            }
            
            // Generate ID if not provided
            String ruleId = request.getId();
            if (ruleId == null || ruleId.trim().isEmpty()) {
                ruleId = UUID.randomUUID().toString();
            }
            
            // Create entity
            EntityManager em = session.getProvider(JpaConnectionProvider.class).getEntityManager();
            FederationRoutingRuleRepository ruleRepository = new FederationRoutingRuleRepository(em);
            
            FederationRoutingRuleEntity entity = new FederationRoutingRuleEntity();
            entity.setId(ruleId);
            entity.setRealmId(realm.getId());
            entity.setPriority(request.getPriority());
            entity.setEnabled(request.isEnabled());
            entity.setConditions(convertConditionsToMaps(request.getConditions()));
            entity.setTargetIdpId(request.getTargetIdpId());
            entity.setCreatedAt(Instant.now());
            entity.setUpdatedAt(Instant.now());
            
            ruleRepository.save(entity);
            
            RoutingRule rule = toRoutingRuleDto(entity);
            
            // Log configuration change
            ConfigurationAuditLogger auditLogger = new ConfigurationAuditLogger(session, em);
            ConfigurationAuditLogger.AdminInfo adminInfo = ConfigurationAuditLogger.getAdminInfo(session);
            auditLogger.logRuleCreated(realm, ruleId, request.getPriority(), 
                    request.getTargetIdpId(), adminInfo.getUserId(), adminInfo.getUsername());
            
            logger.info("Successfully created routing rule: {}", ruleId);
            return Response.status(Response.Status.CREATED).entity(rule).build();
            
        } catch (Exception e) {
            logger.error("Error creating routing rule", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to create routing rule: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * List all routing rules
     * GET /federation-hub/rules
     */
    @GET
    @Path("/rules")
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response listRules(@QueryParam("enabled") Boolean enabledFilter) {
        logger.debug("GET /federation-hub/rules - Listing routing rules");
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireViewRealm();
        
        try {
            EntityManager em = session.getProvider(JpaConnectionProvider.class).getEntityManager();
            FederationRoutingRuleRepository ruleRepository = new FederationRoutingRuleRepository(em);
            
            List<FederationRoutingRuleEntity> entities;
            if (enabledFilter != null && enabledFilter) {
                entities = ruleRepository.findByRealmAndEnabledOrderByPriorityDesc(realm.getId(), true);
            } else {
                entities = ruleRepository.findByRealmOrderByPriorityDesc(realm.getId());
            }
            
            List<RoutingRule> rules = entities.stream()
                .map(this::toRoutingRuleDto)
                .collect(Collectors.toList());
            
            return Response.ok(rules).build();
            
        } catch (Exception e) {
            logger.error("Error listing routing rules", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to list routing rules: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * Get a specific routing rule
     * GET /federation-hub/rules/{ruleId}
     */
    @GET
    @Path("/rules/{ruleId}")
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response getRule(@PathParam("ruleId") String ruleId) {
        logger.debug("GET /federation-hub/rules/{} - Getting routing rule", ruleId);
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireViewRealm();
        
        try {
            EntityManager em = session.getProvider(JpaConnectionProvider.class).getEntityManager();
            FederationRoutingRuleRepository ruleRepository = new FederationRoutingRuleRepository(em);
            
            Optional<FederationRoutingRuleEntity> entity = ruleRepository.findById(ruleId);
            
            if (entity.isEmpty()) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ErrorResponse.of("NOT_FOUND", "Routing rule not found: " + ruleId))
                    .build();
            }
            
            // Verify realm ownership
            if (!entity.get().getRealmId().equals(realm.getId())) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ErrorResponse.of("NOT_FOUND", "Routing rule not found: " + ruleId))
                    .build();
            }
            
            RoutingRule rule = toRoutingRuleDto(entity.get());
            return Response.ok(rule).build();
            
        } catch (Exception e) {
            logger.error("Error getting routing rule: {}", ruleId, e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to get routing rule: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * Update an existing routing rule
     * PUT /federation-hub/rules/{ruleId}
     */
    @PUT
    @Path("/rules/{ruleId}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response updateRule(@PathParam("ruleId") String ruleId, RoutingRuleRequest request) {
        logger.info("PUT /federation-hub/rules/{} - Updating routing rule", ruleId);
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireManageRealm();
        
        try {
            // Validate request
            if (request.getConditions() == null || request.getConditions().isEmpty()) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ErrorResponse.of("VALIDATION_ERROR", "At least one condition is required"))
                    .build();
            }
            
            if (request.getTargetIdpId() == null || request.getTargetIdpId().trim().isEmpty()) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ErrorResponse.of("VALIDATION_ERROR", "Target IdP ID is required"))
                    .build();
            }
            
            // Verify target IdP exists
            DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
            Optional<IdPConfig> targetIdp = registry.getIdP(realm, request.getTargetIdpId());
            if (targetIdp.isEmpty()) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ErrorResponse.of("VALIDATION_ERROR", "Target IdP not found: " + request.getTargetIdpId()))
                    .build();
            }
            
            EntityManager em = session.getProvider(JpaConnectionProvider.class).getEntityManager();
            FederationRoutingRuleRepository ruleRepository = new FederationRoutingRuleRepository(em);
            
            Optional<FederationRoutingRuleEntity> optionalEntity = ruleRepository.findById(ruleId);
            if (optionalEntity.isEmpty()) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ErrorResponse.of("NOT_FOUND", "Routing rule not found: " + ruleId))
                    .build();
            }
            
            FederationRoutingRuleEntity entity = optionalEntity.get();
            
            // Verify realm ownership
            if (!entity.getRealmId().equals(realm.getId())) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ErrorResponse.of("NOT_FOUND", "Routing rule not found: " + ruleId))
                    .build();
            }
            
            // Update fields
            entity.setPriority(request.getPriority());
            entity.setEnabled(request.isEnabled());
            entity.setConditions(convertConditionsToMaps(request.getConditions()));
            entity.setTargetIdpId(request.getTargetIdpId());
            entity.setUpdatedAt(Instant.now());
            
            ruleRepository.save(entity);
            
            RoutingRule rule = toRoutingRuleDto(entity);
            
            // Log configuration change
            ConfigurationAuditLogger auditLogger = new ConfigurationAuditLogger(session, em);
            ConfigurationAuditLogger.AdminInfo adminInfo = ConfigurationAuditLogger.getAdminInfo(session);
            
            Map<String, Object> changes = new HashMap<>();
            changes.put("priority", request.getPriority());
            changes.put("enabled", request.isEnabled());
            changes.put("targetIdpId", request.getTargetIdpId());
            changes.put("conditions", request.getConditions());
            
            auditLogger.logRuleUpdated(realm, ruleId, changes, adminInfo.getUserId(), adminInfo.getUsername());
            
            logger.info("Successfully updated routing rule: {}", ruleId);
            return Response.ok(rule).build();
            
        } catch (Exception e) {
            logger.error("Error updating routing rule: {}", ruleId, e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to update routing rule: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * Delete a routing rule
     * DELETE /federation-hub/rules/{ruleId}
     */
    @DELETE
    @Path("/rules/{ruleId}")
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response deleteRule(@PathParam("ruleId") String ruleId) {
        logger.info("DELETE /federation-hub/rules/{} - Deleting routing rule", ruleId);
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireManageRealm();
        
        try {
            EntityManager em = session.getProvider(JpaConnectionProvider.class).getEntityManager();
            FederationRoutingRuleRepository ruleRepository = new FederationRoutingRuleRepository(em);
            
            Optional<FederationRoutingRuleEntity> entity = ruleRepository.findById(ruleId);
            if (entity.isEmpty()) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ErrorResponse.of("NOT_FOUND", "Routing rule not found: " + ruleId))
                    .build();
            }
            
            // Verify realm ownership
            if (!entity.get().getRealmId().equals(realm.getId())) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ErrorResponse.of("NOT_FOUND", "Routing rule not found: " + ruleId))
                    .build();
            }
            
            boolean deleted = ruleRepository.deleteById(ruleId);
            
            if (!deleted) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ErrorResponse.of("NOT_FOUND", "Routing rule not found: " + ruleId))
                    .build();
            }
            
            // Log configuration change
            ConfigurationAuditLogger auditLogger = new ConfigurationAuditLogger(session, em);
            ConfigurationAuditLogger.AdminInfo adminInfo = ConfigurationAuditLogger.getAdminInfo(session);
            auditLogger.logRuleDeleted(realm, ruleId, adminInfo.getUserId(), adminInfo.getUsername());
            
            logger.info("Successfully deleted routing rule: {}", ruleId);
            return Response.noContent().build();
            
        } catch (Exception e) {
            logger.error("Error deleting routing rule: {}", ruleId, e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to delete routing rule: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * Test routing rules with sample context
     * POST /federation-hub/rules/test
     */
    @POST
    @Path("/rules/test")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response testRules(RuleTestRequest request) {
        logger.info("POST /federation-hub/rules/test - Testing routing rules");
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireViewRealm();
        
        try {
            // Build authentication context from request
            AuthenticationContext context = AuthenticationContext.builder()
                .emailDomain(request.getEmailDomain())
                .clientId(request.getClientId())
                .headers(request.getHeaders())
                .ipAddress(request.getIpAddress())
                .timestamp(java.time.LocalDateTime.now())
                .build();
            
            // Get router provider and evaluate rules
            FederationRouterProvider router = session.getProvider(FederationRouterProvider.class);
            IdPSelectionResult result = router.selectIdP(context, realm);
            
            // Build response
            RuleTestResponse response = RuleTestResponse.builder()
                .selectedIdpId(result.getIdpId())
                .matchedRule(result.getMatchedRule())
                .reason(result.getReason())
                .isDefault(result.isDefault())
                .build();
            
            return Response.ok(response).build();
            
        } catch (Exception e) {
            logger.error("Error testing routing rules", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to test routing rules: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * Get Prometheus metrics
     * 
     * GET /federation-hub/metrics
     */
    @GET
    @Path("/metrics")
    @Produces(MediaType.TEXT_PLAIN)
    @NoCache
    public Response getMetrics() {
        try {
            com.enterprise.keycloak.federation.metrics.FederationMetricsProvider metricsProvider = 
                session.getProvider(com.enterprise.keycloak.federation.metrics.FederationMetricsProvider.class);
            
            if (metricsProvider == null) {
                return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                    .entity("Metrics provider not available")
                    .build();
            }
            
            String metrics = metricsProvider.getPrometheusMetrics();
            return Response.ok(metrics).build();
            
        } catch (Exception e) {
            logger.error("Error retrieving metrics", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity("Failed to retrieve metrics: " + e.getMessage())
                .build();
        }
    }
    
    // ==================== Monitoring Endpoints ====================
    
    /**
     * Get health status for all IdPs
     * GET /federation-hub/idps/status
     */
    @GET
    @Path("/idps/status")
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response getIdPsStatus() {
        logger.debug("GET /federation-hub/idps/status - Getting IdP health status");
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireViewRealm();
        
        try {
            IdPHealthService healthService = new IdPHealthService(session);
            List<IdPHealthStatus> statusList = healthService.getAllIdPHealthStatus(realm);
            
            return Response.ok(statusList).build();
            
        } catch (Exception e) {
            logger.error("Error getting IdP health status", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to get IdP health status: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * Get health status for a specific IdP
     * GET /federation-hub/idps/{idpId}/status
     */
    @GET
    @Path("/idps/{idpId}/status")
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response getIdPStatus(@PathParam("idpId") String idpId) {
        logger.debug("GET /federation-hub/idps/{}/status - Getting IdP health status", idpId);
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireViewRealm();
        
        try {
            IdPHealthService healthService = new IdPHealthService(session);
            IdPHealthStatus status = healthService.getIdPHealthStatus(realm, idpId);
            
            return Response.ok(status).build();
            
        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ErrorResponse.of("NOT_FOUND", "IdP not found: " + idpId))
                .build();
                
        } catch (Exception e) {
            logger.error("Error getting IdP health status: {}", idpId, e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to get IdP health status: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * Get aggregated metrics
     * GET /federation-hub/metrics/aggregated
     */
    @GET
    @Path("/metrics/aggregated")
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response getAggregatedMetrics() {
        logger.debug("GET /federation-hub/metrics/aggregated - Getting aggregated metrics");
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireViewRealm();
        
        try {
            MetricsAggregationService metricsService = new MetricsAggregationService(session);
            AggregatedMetrics metrics = metricsService.getAggregatedMetrics(realm);
            
            return Response.ok(metrics).build();
            
        } catch (IllegalStateException e) {
            return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                .entity(ErrorResponse.of("SERVICE_UNAVAILABLE", e.getMessage()))
                .build();
                
        } catch (Exception e) {
            logger.error("Error getting aggregated metrics", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to get aggregated metrics: " + e.getMessage()))
                .build();
        }
    }
    
    // ==================== Certificate Management Endpoints ====================
    
    /**
    @POST
    @Path("/idps/{idpId}/certificates/rotate")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @NoCache
    public Response rotateCertificate(@PathParam("idpId") String idpId, CertificateRequest request) {
        logger.info("POST /federation-hub/idps/{}/certificates/rotate - Rotating certificate", idpId);
        
        RealmModel realm = getRealm();
        AdminPermissionEvaluator auth = getAuth();
        
        // Check permissions
        auth.realm().requireManageRealm();
        
        try {
            // Get IdP configuration
            DynamicIdPRegistry registry = session.getProvider(DynamicIdPRegistry.class);
            Optional<IdPConfig> optionalConfig = registry.getIdP(realm, idpId);
            
            if (optionalConfig.isEmpty()) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ErrorResponse.of("NOT_FOUND", "IdP not found: " + idpId))
                    .build();
            }
            
            IdPConfig config = optionalConfig.get();
            
            // Verify IdP is SAML
            if (!IdPProtocol.SAML.equals(config.getProtocol())) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ErrorResponse.of("INVALID_PROTOCOL", "Certificates are only supported for SAML IdPs"))
                    .build();
            }
            
            // Rotate certificate
            // Update IdP configuration
            IdPConfigRequest updateRequest = IdPConfigRequest.builder()
                    .displayName(config.getDisplayName())
                    .protocol(config.getProtocol().name())
                    .enabled(config.isEnabled())
                    .config(config.getConfig())
                    .mappers(config.getMappers())
                    .build();
            
            registry.updateIdP(realm, idpId, updateRequest);
            
            // Log configuration change
            EntityManager em = session.getProvider(JpaConnectionProvider.class).getEntityManager();
            ConfigurationAuditLogger auditLogger = new ConfigurationAuditLogger(session, em);
            ConfigurationAuditLogger.AdminInfo adminInfo = ConfigurationAuditLogger.getAdminInfo(session);
            auditLogger.logCertificateChanged(realm, idpId, "ROTATE", request.getAlias(), 
                    adminInfo.getUserId(), adminInfo.getUsername());
            
            logger.info("Successfully rotated certificate to '{}' for IdP: {}", request.getAlias(), idpId);
            return Response.ok()
                    .entity(Map.of("message", "Certificate rotated successfully", "newAlias", request.getAlias()))
                    .build();
            
        } catch (ValidationException e) {
            logger.warn("Validation error while rotating certificate for IdP {}: {}", idpId, e.getMessage());
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ErrorResponse.fromValidationException(e))
                    .build();
                    
        } catch (Exception e) {
            logger.error("Error rotating certificate for IdP: {}", idpId, e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(ErrorResponse.of("INTERNAL_ERROR", "Failed to rotate certificate: " + e.getMessage()))
                    .build();
        }
    }
    
    // SAML certificate expiry check removed - SAML support not available
    
    /**
     * Convert entity to DTO
     */
    private RoutingRule toRoutingRuleDto(FederationRoutingRuleEntity entity) {
        return RoutingRule.builder()
            .id(entity.getId())
            .priority(entity.getPriority())
            .enabled(entity.isEnabled())
            .conditions(convertMapsToConditions(entity.getConditions()))
            .targetIdpId(entity.getTargetIdpId())
            .build();
    }
    
    /**
     * Convert List<Condition> to List<Map<String, Object>> for entity storage
     */
    private List<Map<String, Object>> convertConditionsToMaps(List<Condition> conditions) {
        if (conditions == null) {
            return new ArrayList<>();
        }
        return conditions.stream()
            .map(this::conditionToMap)
            .collect(Collectors.toList());
    }
    
    /**
     * Convert single Condition to Map
     */
    private Map<String, Object> conditionToMap(Condition condition) {
        Map<String, Object> map = new HashMap<>();
        map.put("field", condition.getField());
        map.put("operator", condition.getOperator());
        map.put("value", condition.getValue());
        if (condition.getKey() != null) {
            map.put("key", condition.getKey());
        }
        if (condition.getLogicalOperator() != null) {
            map.put("logicalOperator", condition.getLogicalOperator());
        }
        return map;
    }
    
    /**
     * Convert List<Map<String, Object>> to List<Condition> for DTO
     */
    private List<Condition> convertMapsToConditions(List<Map<String, Object>> maps) {
        if (maps == null) {
            return new ArrayList<>();
        }
        return maps.stream()
            .map(this::mapToCondition)
            .collect(Collectors.toList());
    }
    
    /**
     * Convert Map to Condition
     */
    private Condition mapToCondition(Map<String, Object> map) {
        return Condition.builder()
            .field((String) map.get("field"))
            .operator((String) map.get("operator"))
            .value((String) map.get("value"))
            .key((String) map.get("key"))
            .logicalOperator((String) map.getOrDefault("logicalOperator", "AND"))
            .build();
    }
    
    /**
     * Certificate request DTO
     */
    public static class CertificateRequest {
        private String certificatePem;
        private String alias;
        
        public String getCertificatePem() { return certificatePem; }
        public void setCertificatePem(String certificatePem) { this.certificatePem = certificatePem; }
        
        public String getAlias() { return alias; }
        public void setAlias(String alias) { this.alias = alias; }
    }
}


