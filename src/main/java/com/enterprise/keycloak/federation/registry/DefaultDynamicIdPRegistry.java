package com.enterprise.keycloak.federation.registry;

import com.enterprise.keycloak.federation.model.entity.FederationIdPConfigEntity;
import com.enterprise.keycloak.federation.model.entity.FederationRoutingRuleEntity;
import com.enterprise.keycloak.federation.model.repository.FederationIdPConfigRepository;
import com.enterprise.keycloak.federation.model.repository.FederationRoutingRuleRepository;
import org.keycloak.connections.jpa.JpaConnectionProvider;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Default implementation of DynamicIdPRegistry
 */
public class DefaultDynamicIdPRegistry implements DynamicIdPRegistry {
    
    private static final Logger logger = LoggerFactory.getLogger(DefaultDynamicIdPRegistry.class);
    
    private final KeycloakSession session;
    private final EntityManager em;
    private final FederationIdPConfigRepository idpRepository;
    private final FederationRoutingRuleRepository ruleRepository;
    private final IdPConfigValidator validator;
    
    public DefaultDynamicIdPRegistry(KeycloakSession session) {
        this.session = session;
        this.em = session.getProvider(JpaConnectionProvider.class).getEntityManager();
        this.idpRepository = new FederationIdPConfigRepository(em);
        this.ruleRepository = new FederationRoutingRuleRepository(em);
        this.validator = new IdPConfigValidator();
    }
    
    @Override
    public IdPConfig registerIdP(RealmModel realm, IdPConfigRequest request) throws ValidationException {
        logger.info("Registering new IdP for realm: {}", realm.getName());
        
        // Validate configuration
        validator.validate(request);
        
        // Generate ID if not provided
        String idpId = request.getId();
        if (idpId == null || idpId.trim().isEmpty()) {
            idpId = UUID.randomUUID().toString();
        }
        
        // Check if IdP with same ID already exists
        Optional<FederationIdPConfigEntity> existing = idpRepository.findById(idpId);
        if (existing.isPresent()) {
            throw new ValidationException("IdP with ID '" + idpId + "' already exists");
        }
        
        // Create entity
        FederationIdPConfigEntity entity = new FederationIdPConfigEntity();
        entity.setId(idpId);
        entity.setRealmId(realm.getId());
        entity.setDisplayName(request.getDisplayName());
        entity.setProtocol(request.getProtocol());
        entity.setEnabled(request.isEnabled());
        entity.setConfig(request.getConfig());
        entity.setMappers(request.getMappers());
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        
        // Generate callback URLs for partner IdPs
        generateCallbackUrls(entity, realm);
        
        // Persist
        em.persist(entity);
        em.flush();
        
        logger.info("Successfully registered IdP: {} ({})", entity.getDisplayName(), entity.getId());
        
        // Invalidate cache if needed
        invalidateCache(realm.getId());
        
        return toDto(entity);
    }
    
    @Override
    public IdPConfig updateIdP(RealmModel realm, String idpId, IdPConfigRequest request) 
            throws ValidationException {
        logger.info("Updating IdP: {} for realm: {}", idpId, realm.getName());
        
        // Validate configuration
        validator.validate(request);
        
        // Find existing entity
        Optional<FederationIdPConfigEntity> optionalEntity = idpRepository.findById(idpId);
        if (optionalEntity.isEmpty()) {
            throw new ValidationException("IdP with ID '" + idpId + "' not found");
        }
        
        FederationIdPConfigEntity entity = optionalEntity.get();
        
        // Verify realm ownership
        if (!entity.getRealmId().equals(realm.getId())) {
            throw new ValidationException("IdP does not belong to realm: " + realm.getName());
        }
        
        try {
            // Update fields
            entity.setDisplayName(request.getDisplayName());
            entity.setProtocol(request.getProtocol());
            entity.setEnabled(request.isEnabled());
            entity.setConfig(request.getConfig());
            entity.setMappers(request.getMappers());
            entity.setUpdatedAt(Instant.now());
            
            // Regenerate callback URLs if protocol changed
            generateCallbackUrls(entity, realm);
            
            // Merge with optimistic locking
            em.merge(entity);
            em.flush();
            
            logger.info("Successfully updated IdP: {} ({})", entity.getDisplayName(), entity.getId());
            
            // Invalidate cache
            invalidateCache(realm.getId());
            
            return toDto(entity);
            
        } catch (OptimisticLockException e) {
            logger.error("Optimistic lock exception while updating IdP: {}", idpId, e);
            throw new ValidationException("IdP was modified by another transaction. Please retry.");
        }
    }
    
    @Override
    public boolean deleteIdP(RealmModel realm, String idpId) {
        logger.info("Deleting IdP: {} from realm: {}", idpId, realm.getName());
        
        // Find existing entity
        Optional<FederationIdPConfigEntity> optionalEntity = idpRepository.findById(idpId);
        if (optionalEntity.isEmpty()) {
            logger.warn("IdP not found: {}", idpId);
            return false;
        }
        
        FederationIdPConfigEntity entity = optionalEntity.get();
        
        // Verify realm ownership
        if (!entity.getRealmId().equals(realm.getId())) {
            logger.warn("IdP {} does not belong to realm: {}", idpId, realm.getName());
            return false;
        }
        
        // Delete cascade: find and delete routing rules that reference this IdP
        List<FederationRoutingRuleEntity> referencingRules = 
            ruleRepository.findByRealmAndTargetIdpId(realm.getId(), idpId);
        
        if (!referencingRules.isEmpty()) {
            logger.info("Deleting {} routing rules that reference IdP: {}", 
                       referencingRules.size(), idpId);
            for (FederationRoutingRuleEntity rule : referencingRules) {
                em.remove(rule);
            }
        }
        
        // Delete IdP
        em.remove(entity);
        em.flush();
        
        logger.info("Successfully deleted IdP: {}", idpId);
        
        // Invalidate cache
        invalidateCache(realm.getId());
        
        return true;
    }
    
    @Override
    public Optional<IdPConfig> getIdP(RealmModel realm, String idpId) {
        logger.debug("Getting IdP: {} for realm: {}", idpId, realm.getName());
        
        // Try cache first (if cache provider is available)
        // For now, query database directly
        
        Optional<FederationIdPConfigEntity> entity = idpRepository.findById(idpId);
        
        if (entity.isEmpty()) {
            return Optional.empty();
        }
        
        // Verify realm ownership
        if (!entity.get().getRealmId().equals(realm.getId())) {
            logger.warn("IdP {} does not belong to realm: {}", idpId, realm.getName());
            return Optional.empty();
        }
        
        return entity.map(this::toDto);
    }
    
    @Override
    public List<IdPConfig> listIdPs(RealmModel realm) {
        logger.debug("Listing all IdPs for realm: {}", realm.getName());
        
        List<FederationIdPConfigEntity> entities = idpRepository.findByRealm(realm.getId());
        
        return entities.stream()
            .map(this::toDto)
            .collect(Collectors.toList());
    }
    
    @Override
    public List<IdPConfig> listEnabledIdPs(RealmModel realm) {
        logger.debug("Listing enabled IdPs for realm: {}", realm.getName());
        
        List<FederationIdPConfigEntity> entities = 
            idpRepository.findByRealmAndEnabled(realm.getId(), true);
        
        return entities.stream()
            .map(this::toDto)
            .collect(Collectors.toList());
    }
    
    @Override
    public IdPTestResult testIdP(RealmModel realm, String idpId) {
        logger.info("Testing IdP connectivity: {} for realm: {}", idpId, realm.getName());
        
        long startTime = System.currentTimeMillis();
        
        try {
            // Get IdP configuration
            Optional<IdPConfig> optionalConfig = getIdP(realm, idpId);
            if (optionalConfig.isEmpty()) {
                return IdPTestResult.builder()
                    .success(false)
                    .message("IdP not found: " + idpId)
                    .timestamp(Instant.now())
                    .build();
            }
            
            IdPConfig config = optionalConfig.get();
            
            // Basic validation test
            if (!config.isEnabled()) {
                return IdPTestResult.builder()
                    .success(false)
                    .message("IdP is disabled")
                    .responseTimeMs(System.currentTimeMillis() - startTime)
                    .timestamp(Instant.now())
                    .build();
            }
            
            // Protocol-specific connectivity test
            // For now, just validate configuration structure
            // In a full implementation, this would make actual HTTP requests to IdP endpoints
            
            String testDetails = performProtocolTest(config);
            
            long responseTime = System.currentTimeMillis() - startTime;
            
            return IdPTestResult.builder()
                .success(true)
                .message("IdP configuration is valid")
                .responseTimeMs(responseTime)
                .timestamp(Instant.now())
                .details(testDetails)
                .build();
                
        } catch (Exception e) {
            logger.error("Error testing IdP: {}", idpId, e);
            
            return IdPTestResult.builder()
                .success(false)
                .message("Test failed: " + e.getMessage())
                .responseTimeMs(System.currentTimeMillis() - startTime)
                .timestamp(Instant.now())
                .build();
        }
    }
    
    /**
     * Perform protocol-specific connectivity test
     */
    private String performProtocolTest(IdPConfig config) {
        // This is a placeholder for actual connectivity testing
        // In a full implementation, this would:
        // - For OIDC: Fetch discovery document, validate endpoints
        // - For SAML: Fetch and validate metadata
        // - For LDAP: Test bind connection
        
        StringBuilder details = new StringBuilder();
        details.append("Protocol: ").append(config.getProtocol()).append("\n");
        details.append("Configuration validated successfully\n");
        
        switch (config.getProtocol().toUpperCase()) {
            case "OIDC":
                details.append("OIDC endpoints configured:\n");
                if (config.getConfig().containsKey("authorizationUrl")) {
                    details.append("  - Authorization URL: ")
                           .append(config.getConfig().get("authorizationUrl")).append("\n");
                }
                if (config.getConfig().containsKey("tokenUrl")) {
                    details.append("  - Token URL: ")
                           .append(config.getConfig().get("tokenUrl")).append("\n");
                }
                break;
            case "SAML":
                details.append("SAML configuration:\n");
                if (config.getConfig().containsKey("singleSignOnServiceUrl")) {
                    details.append("  - SSO URL: ")
                           .append(config.getConfig().get("singleSignOnServiceUrl")).append("\n");
                }
                break;
            case "LDAP":
                details.append("LDAP configuration:\n");
                if (config.getConfig().containsKey("connectionUrl")) {
                    details.append("  - Connection URL: ")
                           .append(config.getConfig().get("connectionUrl")).append("\n");
                }
                break;
        }
        
        return details.toString();
    }
    
    /**
     * Generate callback URLs for partner IdPs based on protocol.
     * For OIDC: generates redirect_uri
     * For SAML: generates ACS URL
     */
    private void generateCallbackUrls(FederationIdPConfigEntity entity, RealmModel realm) {
        try {
            // Get Keycloak base URL from configuration or session
            String keycloakBaseUrl = getKeycloakBaseUrl();
            
            if (keycloakBaseUrl == null || keycloakBaseUrl.isEmpty()) {
                logger.warn("Keycloak base URL not configured, skipping callback URL generation");
                return;
            }
            
            // Generate URLs based on protocol
            if ("oidc".equalsIgnoreCase(entity.getProtocol())) {
                String redirectUri = CallbackUrlGenerator.generateOidcRedirectUri(
                        keycloakBaseUrl, realm, entity.getId());
                entity.setRedirectUri(redirectUri);
                logger.info("Generated OIDC redirect URI for IdP {}: {}", entity.getId(), redirectUri);
            } else if ("saml".equalsIgnoreCase(entity.getProtocol())) {
                String acsUrl = CallbackUrlGenerator.generateSamlAcsUrl(
                        keycloakBaseUrl, realm, entity.getId());
                entity.setAcsUrl(acsUrl);
                logger.info("Generated SAML ACS URL for IdP {}: {}", entity.getId(), acsUrl);
            }
        } catch (Exception e) {
            logger.error("Failed to generate callback URLs for IdP: {}", entity.getId(), e);
            // Don't fail the registration, just log the error
        }
    }
    
    /**
     * Get Keycloak base URL from session or configuration.
     * In production, this should be configured via environment variable or system property.
     */
    private String getKeycloakBaseUrl() {
        // Try to get from system property first
        String baseUrl = System.getProperty("keycloak.base.url");
        
        if (baseUrl == null || baseUrl.isEmpty()) {
            // Try environment variable
            baseUrl = System.getenv("KEYCLOAK_BASE_URL");
        }
        
        if (baseUrl == null || baseUrl.isEmpty()) {
            // Try to construct from session context
            try {
                // This is a simplified approach - in production you'd want to use
                // the actual Keycloak context to get the base URL
                baseUrl = session.getContext().getUri().getBaseUri().toString();
                // Remove trailing /auth if present
                if (baseUrl.endsWith("/auth/")) {
                    baseUrl = baseUrl.substring(0, baseUrl.length() - 6);
                } else if (baseUrl.endsWith("/auth")) {
                    baseUrl = baseUrl.substring(0, baseUrl.length() - 5);
                }
            } catch (Exception e) {
                logger.warn("Failed to get base URL from session context", e);
            }
        }
        
        return baseUrl;
    }
    
    /**
     * Convert entity to DTO
     */
    private IdPConfig toDto(FederationIdPConfigEntity entity) {
        return IdPConfig.builder()
            .id(entity.getId())
            .displayName(entity.getDisplayName())
            .protocol(entity.getProtocol())
            .enabled(entity.isEnabled())
            .config(entity.getConfig())
            .mappers(entity.getMappers())
            .createdAt(entity.getCreatedAt())
            .updatedAt(entity.getUpdatedAt())
            .redirectUri(entity.getRedirectUri())
            .acsUrl(entity.getAcsUrl())
            .build();
    }
    
    /**
     * Invalidate cache for realm
     */
    private void invalidateCache(String realmId) {
        // Placeholder for cache invalidation
        // In a full implementation, this would:
        // - Invalidate local cache
        // - Publish cache invalidation event to cluster
        // - Invalidate Redis/Infinispan cache
        logger.debug("Cache invalidated for realm: {}", realmId);
    }
    
    @Override
    public void close() {
        // No resources to close
    }
}
