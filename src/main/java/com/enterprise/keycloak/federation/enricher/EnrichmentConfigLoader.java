package com.enterprise.keycloak.federation.enricher;

import com.enterprise.keycloak.federation.model.entity.FederationEnrichmentConfigEntity;
import com.enterprise.keycloak.federation.model.repository.FederationEnrichmentConfigRepository;
import jakarta.persistence.EntityManager;
import org.jboss.logging.Logger;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Loads enrichment configurations from database.
 */
public class EnrichmentConfigLoader {

    private static final Logger logger = Logger.getLogger(EnrichmentConfigLoader.class);

    private final FederationEnrichmentConfigRepository repository;

    public EnrichmentConfigLoader(EntityManager entityManager) {
        this.repository = new FederationEnrichmentConfigRepository(entityManager);
    }

    /**
     * Load all enabled enrichment configurations for a realm.
     *
     * @param realmId the realm ID
     * @return list of enrichment configurations
     */
    public List<EnrichmentConfig> loadEnabledConfigs(String realmId) {
        List<FederationEnrichmentConfigEntity> entities = repository.findByRealmAndEnabled(realmId, true);
        
        return entities.stream()
                .map(this::toEnrichmentConfig)
                .collect(Collectors.toList());
    }

    /**
     * Load required (non-optional) enrichment configurations for a realm.
     *
     * @param realmId the realm ID
     * @return list of required enrichment configurations
     */
    public List<EnrichmentConfig> loadRequiredConfigs(String realmId) {
        List<FederationEnrichmentConfigEntity> entities = repository.findRequiredByRealm(realmId);
        
        return entities.stream()
                .map(this::toEnrichmentConfig)
                .collect(Collectors.toList());
    }

    /**
     * Load optional enrichment configurations for a realm.
     *
     * @param realmId the realm ID
     * @return list of optional enrichment configurations
     */
    public List<EnrichmentConfig> loadOptionalConfigs(String realmId) {
        List<FederationEnrichmentConfigEntity> entities = repository.findByRealmAndOptional(realmId, true);
        
        return entities.stream()
                .filter(FederationEnrichmentConfigEntity::isEnabled)
                .map(this::toEnrichmentConfig)
                .collect(Collectors.toList());
    }

    /**
     * Convert entity to enrichment config.
     */
    @SuppressWarnings("unchecked")
    private EnrichmentConfig toEnrichmentConfig(FederationEnrichmentConfigEntity entity) {
        // Extract headers
        Map<String, String> headers = new HashMap<>();
        if (entity.getHeaders() != null) {
            entity.getHeaders().forEach((key, value) -> {
                if (value != null) {
                    headers.put(key, String.valueOf(value));
                }
            });
        }

        // Extract mapping
        Map<String, String> mapping = new HashMap<>();
        if (entity.getMapping() != null) {
            entity.getMapping().forEach((key, value) -> {
                if (value != null) {
                    mapping.put(key, String.valueOf(value));
                }
            });
        }

        return EnrichmentConfig.builder()
                .id(entity.getId())
                .name(entity.getName())
                .url(entity.getUrl())
                .method(entity.getMethod())
                .timeoutMs(entity.getTimeoutMs())
                .headers(headers)
                .mapping(mapping)
                .optional(entity.isOptional())
                .enabled(entity.isEnabled())
                .build();
    }
}
