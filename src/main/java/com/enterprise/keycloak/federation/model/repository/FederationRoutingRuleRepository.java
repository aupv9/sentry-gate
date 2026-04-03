package com.enterprise.keycloak.federation.model.repository;

import com.enterprise.keycloak.federation.model.entity.FederationRoutingRuleEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.util.List;
import java.util.Optional;

/**
 * Repository for managing FederationRoutingRuleEntity persistence operations.
 * Provides methods for CRUD operations and custom queries with priority ordering.
 */
public class FederationRoutingRuleRepository {

    private final EntityManager entityManager;

    public FederationRoutingRuleRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /**
     * Save or update a routing rule entity.
     *
     * @param entity the entity to persist
     * @return the persisted entity
     */
    public FederationRoutingRuleEntity save(FederationRoutingRuleEntity entity) {
        if (findById(entity.getId()).isPresent()) {
            return entityManager.merge(entity);
        } else {
            entityManager.persist(entity);
            return entity;
        }
    }

    /**
     * Find a routing rule by ID.
     *
     * @param id the routing rule ID
     * @return Optional containing the entity if found
     */
    public Optional<FederationRoutingRuleEntity> findById(String id) {
        FederationRoutingRuleEntity entity = entityManager.find(FederationRoutingRuleEntity.class, id);
        return Optional.ofNullable(entity);
    }

    /**
     * Find all routing rules for a realm ordered by priority (descending).
     *
     * @param realmId the realm ID
     * @return list of routing rules ordered by priority
     */
    public List<FederationRoutingRuleEntity> findByRealmOrderByPriorityDesc(String realmId) {
        TypedQuery<FederationRoutingRuleEntity> query = entityManager.createQuery(
                "SELECT r FROM FederationRoutingRuleEntity r WHERE r.realmId = :realmId ORDER BY r.priority DESC",
                FederationRoutingRuleEntity.class
        );
        query.setParameter("realmId", realmId);
        return query.getResultList();
    }

    /**
     * Find all enabled routing rules for a realm ordered by priority (descending).
     *
     * @param realmId the realm ID
     * @param enabled the enabled status
     * @return list of enabled routing rules ordered by priority
     */
    public List<FederationRoutingRuleEntity> findByRealmAndEnabledOrderByPriorityDesc(String realmId, boolean enabled) {
        TypedQuery<FederationRoutingRuleEntity> query = entityManager.createQuery(
                "SELECT r FROM FederationRoutingRuleEntity r WHERE r.realmId = :realmId AND r.enabled = :enabled ORDER BY r.priority DESC",
                FederationRoutingRuleEntity.class
        );
        query.setParameter("realmId", realmId);
        query.setParameter("enabled", enabled);
        return query.getResultList();
    }

    /**
     * Find routing rules by target IdP ID.
     *
     * @param targetIdpId the target IdP ID
     * @return list of routing rules
     */
    public List<FederationRoutingRuleEntity> findByTargetIdpId(String targetIdpId) {
        TypedQuery<FederationRoutingRuleEntity> query = entityManager.createQuery(
                "SELECT r FROM FederationRoutingRuleEntity r WHERE r.targetIdpId = :targetIdpId ORDER BY r.priority DESC",
                FederationRoutingRuleEntity.class
        );
        query.setParameter("targetIdpId", targetIdpId);
        return query.getResultList();
    }

    /**
     * Find routing rules by realm and target IdP ID.
     *
     * @param realmId     the realm ID
     * @param targetIdpId the target IdP ID
     * @return list of routing rules
     */
    public List<FederationRoutingRuleEntity> findByRealmAndTargetIdpId(String realmId, String targetIdpId) {
        TypedQuery<FederationRoutingRuleEntity> query = entityManager.createQuery(
                "SELECT r FROM FederationRoutingRuleEntity r WHERE r.realmId = :realmId AND r.targetIdpId = :targetIdpId ORDER BY r.priority DESC",
                FederationRoutingRuleEntity.class
        );
        query.setParameter("realmId", realmId);
        query.setParameter("targetIdpId", targetIdpId);
        return query.getResultList();
    }

    /**
     * Find routing rules with pagination.
     *
     * @param realmId     the realm ID
     * @param firstResult the first result index
     * @param maxResults  the maximum number of results
     * @return list of routing rules ordered by priority
     */
    public List<FederationRoutingRuleEntity> findByRealmWithPagination(String realmId, int firstResult, int maxResults) {
        TypedQuery<FederationRoutingRuleEntity> query = entityManager.createQuery(
                "SELECT r FROM FederationRoutingRuleEntity r WHERE r.realmId = :realmId ORDER BY r.priority DESC",
                FederationRoutingRuleEntity.class
        );
        query.setParameter("realmId", realmId);
        query.setFirstResult(firstResult);
        query.setMaxResults(maxResults);
        return query.getResultList();
    }

    /**
     * Count routing rules for a realm.
     *
     * @param realmId the realm ID
     * @return count of routing rules
     */
    public long countByRealm(String realmId) {
        TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(r) FROM FederationRoutingRuleEntity r WHERE r.realmId = :realmId",
                Long.class
        );
        query.setParameter("realmId", realmId);
        return query.getSingleResult();
    }

    /**
     * Get the highest priority value for a realm.
     *
     * @param realmId the realm ID
     * @return the highest priority value, or 0 if no rules exist
     */
    public int getMaxPriorityByRealm(String realmId) {
        TypedQuery<Integer> query = entityManager.createQuery(
                "SELECT COALESCE(MAX(r.priority), 0) FROM FederationRoutingRuleEntity r WHERE r.realmId = :realmId",
                Integer.class
        );
        query.setParameter("realmId", realmId);
        return query.getSingleResult();
    }

    /**
     * Delete a routing rule by ID.
     *
     * @param id the routing rule ID
     * @return true if deleted, false if not found
     */
    public boolean deleteById(String id) {
        Optional<FederationRoutingRuleEntity> entity = findById(id);
        if (entity.isPresent()) {
            entityManager.remove(entity.get());
            return true;
        }
        return false;
    }

    /**
     * Delete all routing rules for a target IdP.
     * Used when an IdP is deleted (cascade delete).
     *
     * @param targetIdpId the target IdP ID
     * @return number of deleted rules
     */
    public int deleteByTargetIdpId(String targetIdpId) {
        return entityManager.createQuery(
                "DELETE FROM FederationRoutingRuleEntity r WHERE r.targetIdpId = :targetIdpId"
        ).setParameter("targetIdpId", targetIdpId).executeUpdate();
    }

    /**
     * Check if a routing rule exists by ID.
     *
     * @param id the routing rule ID
     * @return true if exists, false otherwise
     */
    public boolean existsById(String id) {
        TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(r) FROM FederationRoutingRuleEntity r WHERE r.id = :id",
                Long.class
        );
        query.setParameter("id", id);
        return query.getSingleResult() > 0;
    }
}
