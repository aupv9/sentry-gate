package com.enterprise.keycloak.federation.model.repository;

import com.enterprise.keycloak.federation.model.entity.FederationIdPConfigEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.util.List;
import java.util.Optional;

/**
 * Repository for managing FederationIdPConfigEntity persistence operations.
 * Provides methods for CRUD operations and custom queries.
 */
public class FederationIdPConfigRepository {

    private final EntityManager entityManager;

    public FederationIdPConfigRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /**
     * Save or update an IdP configuration entity.
     *
     * @param entity the entity to persist
     * @return the persisted entity
     */
    public FederationIdPConfigEntity save(FederationIdPConfigEntity entity) {
        if (findById(entity.getId()).isPresent()) {
            return entityManager.merge(entity);
        } else {
            entityManager.persist(entity);
            return entity;
        }
    }

    /**
     * Find an IdP configuration by ID.
     *
     * @param id the IdP configuration ID
     * @return Optional containing the entity if found
     */
    public Optional<FederationIdPConfigEntity> findById(String id) {
        FederationIdPConfigEntity entity = entityManager.find(FederationIdPConfigEntity.class, id);
        return Optional.ofNullable(entity);
    }

    /**
     * Find all IdP configurations for a realm.
     *
     * @param realmId the realm ID
     * @return list of IdP configurations
     */
    public List<FederationIdPConfigEntity> findByRealm(String realmId) {
        TypedQuery<FederationIdPConfigEntity> query = entityManager.createQuery(
                "SELECT i FROM FederationIdPConfigEntity i WHERE i.realmId = :realmId ORDER BY i.displayName",
                FederationIdPConfigEntity.class
        );
        query.setParameter("realmId", realmId);
        return query.getResultList();
    }

    /**
     * Find all enabled IdP configurations for a realm.
     *
     * @param realmId the realm ID
     * @return list of enabled IdP configurations
     */
    public List<FederationIdPConfigEntity> findByRealmAndEnabled(String realmId, boolean enabled) {
        TypedQuery<FederationIdPConfigEntity> query = entityManager.createQuery(
                "SELECT i FROM FederationIdPConfigEntity i WHERE i.realmId = :realmId AND i.enabled = :enabled ORDER BY i.displayName",
                FederationIdPConfigEntity.class
        );
        query.setParameter("realmId", realmId);
        query.setParameter("enabled", enabled);
        return query.getResultList();
    }

    /**
     * Find IdP configurations by realm and protocol.
     *
     * @param realmId  the realm ID
     * @param protocol the protocol type (oidc, saml, ldap)
     * @return list of IdP configurations
     */
    public List<FederationIdPConfigEntity> findByRealmAndProtocol(String realmId, String protocol) {
        TypedQuery<FederationIdPConfigEntity> query = entityManager.createQuery(
                "SELECT i FROM FederationIdPConfigEntity i WHERE i.realmId = :realmId AND i.protocol = :protocol ORDER BY i.displayName",
                FederationIdPConfigEntity.class
        );
        query.setParameter("realmId", realmId);
        query.setParameter("protocol", protocol);
        return query.getResultList();
    }

    /**
     * Find IdP configurations with pagination.
     *
     * @param realmId    the realm ID
     * @param firstResult the first result index
     * @param maxResults  the maximum number of results
     * @return list of IdP configurations
     */
    public List<FederationIdPConfigEntity> findByRealmWithPagination(String realmId, int firstResult, int maxResults) {
        TypedQuery<FederationIdPConfigEntity> query = entityManager.createQuery(
                "SELECT i FROM FederationIdPConfigEntity i WHERE i.realmId = :realmId ORDER BY i.displayName",
                FederationIdPConfigEntity.class
        );
        query.setParameter("realmId", realmId);
        query.setFirstResult(firstResult);
        query.setMaxResults(maxResults);
        return query.getResultList();
    }

    /**
     * Count IdP configurations for a realm.
     *
     * @param realmId the realm ID
     * @return count of IdP configurations
     */
    public long countByRealm(String realmId) {
        TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(i) FROM FederationIdPConfigEntity i WHERE i.realmId = :realmId",
                Long.class
        );
        query.setParameter("realmId", realmId);
        return query.getSingleResult();
    }

    /**
     * Delete an IdP configuration by ID.
     *
     * @param id the IdP configuration ID
     * @return true if deleted, false if not found
     */
    public boolean deleteById(String id) {
        Optional<FederationIdPConfigEntity> entity = findById(id);
        if (entity.isPresent()) {
            entityManager.remove(entity.get());
            return true;
        }
        return false;
    }

    /**
     * Check if an IdP configuration exists by ID.
     *
     * @param id the IdP configuration ID
     * @return true if exists, false otherwise
     */
    public boolean existsById(String id) {
        TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(i) FROM FederationIdPConfigEntity i WHERE i.id = :id",
                Long.class
        );
        query.setParameter("id", id);
        return query.getSingleResult() > 0;
    }
}
