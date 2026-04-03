package com.enterprise.keycloak.federation.model.repository;

import com.enterprise.keycloak.federation.model.entity.FederationEnrichmentConfigEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.util.List;
import java.util.Optional;

/**
 * Repository for managing FederationEnrichmentConfigEntity persistence operations.
 * Provides methods for CRUD operations and custom queries.
 */
public class FederationEnrichmentConfigRepository {

    private final EntityManager entityManager;

    public FederationEnrichmentConfigRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /**
     * Save or update an enrichment configuration entity.
     *
     * @param entity the entity to persist
     * @return the persisted entity
     */
    public FederationEnrichmentConfigEntity save(FederationEnrichmentConfigEntity entity) {
        if (findById(entity.getId()).isPresent()) {
            return entityManager.merge(entity);
        } else {
            entityManager.persist(entity);
            return entity;
        }
    }

    /**
     * Find an enrichment configuration by ID.
     *
     * @param id the enrichment configuration ID
     * @return Optional containing the entity if found
     */
    public Optional<FederationEnrichmentConfigEntity> findById(String id) {
        FederationEnrichmentConfigEntity entity = entityManager.find(FederationEnrichmentConfigEntity.class, id);
        return Optional.ofNullable(entity);
    }

    /**
     * Find all enrichment configurations for a realm.
     *
     * @param realmId the realm ID
     * @return list of enrichment configurations
     */
    public List<FederationEnrichmentConfigEntity> findByRealm(String realmId) {
        TypedQuery<FederationEnrichmentConfigEntity> query = entityManager.createQuery(
                "SELECT e FROM FederationEnrichmentConfigEntity e WHERE e.realmId = :realmId ORDER BY e.name",
                FederationEnrichmentConfigEntity.class
        );
        query.setParameter("realmId", realmId);
        return query.getResultList();
    }

    /**
     * Find all enabled enrichment configurations for a realm.
     *
     * @param realmId the realm ID
     * @param enabled the enabled status
     * @return list of enabled enrichment configurations
     */
    public List<FederationEnrichmentConfigEntity> findByRealmAndEnabled(String realmId, boolean enabled) {
        TypedQuery<FederationEnrichmentConfigEntity> query = entityManager.createQuery(
                "SELECT e FROM FederationEnrichmentConfigEntity e WHERE e.realmId = :realmId AND e.enabled = :enabled ORDER BY e.name",
                FederationEnrichmentConfigEntity.class
        );
        query.setParameter("realmId", realmId);
        query.setParameter("enabled", enabled);
        return query.getResultList();
    }

    /**
     * Find enrichment configurations by realm and optional flag.
     *
     * @param realmId  the realm ID
     * @param optional the optional flag
     * @return list of enrichment configurations
     */
    public List<FederationEnrichmentConfigEntity> findByRealmAndOptional(String realmId, boolean optional) {
        TypedQuery<FederationEnrichmentConfigEntity> query = entityManager.createQuery(
                "SELECT e FROM FederationEnrichmentConfigEntity e WHERE e.realmId = :realmId AND e.optional = :optional ORDER BY e.name",
                FederationEnrichmentConfigEntity.class
        );
        query.setParameter("realmId", realmId);
        query.setParameter("optional", optional);
        return query.getResultList();
    }

    /**
     * Find required (non-optional) and enabled enrichment configurations for a realm.
     *
     * @param realmId the realm ID
     * @return list of required enrichment configurations
     */
    public List<FederationEnrichmentConfigEntity> findRequiredByRealm(String realmId) {
        TypedQuery<FederationEnrichmentConfigEntity> query = entityManager.createQuery(
                "SELECT e FROM FederationEnrichmentConfigEntity e WHERE e.realmId = :realmId AND e.optional = false AND e.enabled = true ORDER BY e.name",
                FederationEnrichmentConfigEntity.class
        );
        query.setParameter("realmId", realmId);
        return query.getResultList();
    }

    /**
     * Find enrichment configurations by name pattern.
     *
     * @param realmId     the realm ID
     * @param namePattern the name pattern (for LIKE query)
     * @return list of enrichment configurations
     */
    public List<FederationEnrichmentConfigEntity> findByRealmAndNameLike(String realmId, String namePattern) {
        TypedQuery<FederationEnrichmentConfigEntity> query = entityManager.createQuery(
                "SELECT e FROM FederationEnrichmentConfigEntity e WHERE e.realmId = :realmId AND e.name LIKE :namePattern ORDER BY e.name",
                FederationEnrichmentConfigEntity.class
        );
        query.setParameter("realmId", realmId);
        query.setParameter("namePattern", "%" + namePattern + "%");
        return query.getResultList();
    }

    /**
     * Find enrichment configurations with pagination.
     *
     * @param realmId     the realm ID
     * @param firstResult the first result index
     * @param maxResults  the maximum number of results
     * @return list of enrichment configurations
     */
    public List<FederationEnrichmentConfigEntity> findByRealmWithPagination(String realmId, int firstResult, int maxResults) {
        TypedQuery<FederationEnrichmentConfigEntity> query = entityManager.createQuery(
                "SELECT e FROM FederationEnrichmentConfigEntity e WHERE e.realmId = :realmId ORDER BY e.name",
                FederationEnrichmentConfigEntity.class
        );
        query.setParameter("realmId", realmId);
        query.setFirstResult(firstResult);
        query.setMaxResults(maxResults);
        return query.getResultList();
    }

    /**
     * Count enrichment configurations for a realm.
     *
     * @param realmId the realm ID
     * @return count of enrichment configurations
     */
    public long countByRealm(String realmId) {
        TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(e) FROM FederationEnrichmentConfigEntity e WHERE e.realmId = :realmId",
                Long.class
        );
        query.setParameter("realmId", realmId);
        return query.getSingleResult();
    }

    /**
     * Delete an enrichment configuration by ID.
     *
     * @param id the enrichment configuration ID
     * @return true if deleted, false if not found
     */
    public boolean deleteById(String id) {
        Optional<FederationEnrichmentConfigEntity> entity = findById(id);
        if (entity.isPresent()) {
            entityManager.remove(entity.get());
            return true;
        }
        return false;
    }

    /**
     * Check if an enrichment configuration exists by ID.
     *
     * @param id the enrichment configuration ID
     * @return true if exists, false otherwise
     */
    public boolean existsById(String id) {
        TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(e) FROM FederationEnrichmentConfigEntity e WHERE e.id = :id",
                Long.class
        );
        query.setParameter("id", id);
        return query.getSingleResult() > 0;
    }
}
