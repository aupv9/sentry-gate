package com.enterprise.keycloak.federation.model.repository;

import com.enterprise.keycloak.federation.model.entity.FederationAuditEventEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Repository for managing FederationAuditEventEntity persistence operations.
 * Provides methods for CRUD operations and custom queries for audit events.
 */
public class FederationAuditEventRepository {

    private final EntityManager entityManager;

    public FederationAuditEventRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /**
     * Save an audit event entity.
     *
     * @param entity the entity to persist
     * @return the persisted entity
     */
    public FederationAuditEventEntity save(FederationAuditEventEntity entity) {
        entityManager.persist(entity);
        return entity;
    }

    /**
     * Find an audit event by ID.
     *
     * @param id the audit event ID
     * @return Optional containing the entity if found
     */
    public Optional<FederationAuditEventEntity> findById(String id) {
        FederationAuditEventEntity entity = entityManager.find(FederationAuditEventEntity.class, id);
        return Optional.ofNullable(entity);
    }

    /**
     * Find audit events by realm ordered by timestamp (descending).
     *
     * @param realmId the realm ID
     * @return list of audit events
     */
    public List<FederationAuditEventEntity> findByRealmOrderByTimestampDesc(String realmId) {
        TypedQuery<FederationAuditEventEntity> query = entityManager.createQuery(
                "SELECT a FROM FederationAuditEventEntity a WHERE a.realmId = :realmId ORDER BY a.timestamp DESC",
                FederationAuditEventEntity.class
        );
        query.setParameter("realmId", realmId);
        return query.getResultList();
    }

    /**
     * Find audit events by event type.
     *
     * @param eventType the event type
     * @return list of audit events
     */
    public List<FederationAuditEventEntity> findByEventType(String eventType) {
        TypedQuery<FederationAuditEventEntity> query = entityManager.createQuery(
                "SELECT a FROM FederationAuditEventEntity a WHERE a.eventType = :eventType ORDER BY a.timestamp DESC",
                FederationAuditEventEntity.class
        );
        query.setParameter("eventType", eventType);
        return query.getResultList();
    }

    /**
     * Find audit events by correlation ID.
     *
     * @param correlationId the correlation ID
     * @return list of audit events
     */
    public List<FederationAuditEventEntity> findByCorrelationId(String correlationId) {
        TypedQuery<FederationAuditEventEntity> query = entityManager.createQuery(
                "SELECT a FROM FederationAuditEventEntity a WHERE a.correlationId = :correlationId ORDER BY a.timestamp",
                FederationAuditEventEntity.class
        );
        query.setParameter("correlationId", correlationId);
        return query.getResultList();
    }

    /**
     * Find audit events by user ID.
     *
     * @param userId the user ID
     * @return list of audit events
     */
    public List<FederationAuditEventEntity> findByUserId(String userId) {
        TypedQuery<FederationAuditEventEntity> query = entityManager.createQuery(
                "SELECT a FROM FederationAuditEventEntity a WHERE a.userId = :userId ORDER BY a.timestamp DESC",
                FederationAuditEventEntity.class
        );
        query.setParameter("userId", userId);
        return query.getResultList();
    }

    /**
     * Find audit events by IdP ID.
     *
     * @param idpId the IdP ID
     * @return list of audit events
     */
    public List<FederationAuditEventEntity> findByIdpId(String idpId) {
        TypedQuery<FederationAuditEventEntity> query = entityManager.createQuery(
                "SELECT a FROM FederationAuditEventEntity a WHERE a.idpId = :idpId ORDER BY a.timestamp DESC",
                FederationAuditEventEntity.class
        );
        query.setParameter("idpId", idpId);
        return query.getResultList();
    }

    /**
     * Find audit events within a time range.
     *
     * @param realmId the realm ID
     * @param from    the start timestamp
     * @param to      the end timestamp
     * @return list of audit events
     */
    public List<FederationAuditEventEntity> findByRealmAndTimestampBetween(String realmId, Instant from, Instant to) {
        TypedQuery<FederationAuditEventEntity> query = entityManager.createQuery(
                "SELECT a FROM FederationAuditEventEntity a WHERE a.realmId = :realmId AND a.timestamp BETWEEN :from AND :to ORDER BY a.timestamp DESC",
                FederationAuditEventEntity.class
        );
        query.setParameter("realmId", realmId);
        query.setParameter("from", from);
        query.setParameter("to", to);
        return query.getResultList();
    }

    /**
     * Find audit events with pagination.
     *
     * @param realmId     the realm ID
     * @param firstResult the first result index
     * @param maxResults  the maximum number of results
     * @return list of audit events
     */
    public List<FederationAuditEventEntity> findByRealmWithPagination(String realmId, int firstResult, int maxResults) {
        TypedQuery<FederationAuditEventEntity> query = entityManager.createQuery(
                "SELECT a FROM FederationAuditEventEntity a WHERE a.realmId = :realmId ORDER BY a.timestamp DESC",
                FederationAuditEventEntity.class
        );
        query.setParameter("realmId", realmId);
        query.setFirstResult(firstResult);
        query.setMaxResults(maxResults);
        return query.getResultList();
    }

    /**
     * Count audit events for a realm.
     *
     * @param realmId the realm ID
     * @return count of audit events
     */
    public long countByRealm(String realmId) {
        TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(a) FROM FederationAuditEventEntity a WHERE a.realmId = :realmId",
                Long.class
        );
        query.setParameter("realmId", realmId);
        return query.getSingleResult();
    }

    /**
     * Count audit events by event type.
     *
     * @param realmId   the realm ID
     * @param eventType the event type
     * @return count of audit events
     */
    public long countByRealmAndEventType(String realmId, String eventType) {
        TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(a) FROM FederationAuditEventEntity a WHERE a.realmId = :realmId AND a.eventType = :eventType",
                Long.class
        );
        query.setParameter("realmId", realmId);
        query.setParameter("eventType", eventType);
        return query.getSingleResult();
    }

    /**
     * Delete audit events older than a specified timestamp.
     * Used for audit log retention policies.
     *
     * @param before the timestamp before which events should be deleted
     * @return number of deleted events
     */
    public int deleteByTimestampBefore(Instant before) {
        return entityManager.createQuery(
                "DELETE FROM FederationAuditEventEntity a WHERE a.timestamp < :before"
        ).setParameter("before", before).executeUpdate();
    }

    /**
     * Delete audit events for a realm older than a specified timestamp.
     *
     * @param realmId the realm ID
     * @param before  the timestamp before which events should be deleted
     * @return number of deleted events
     */
    public int deleteByRealmAndTimestampBefore(String realmId, Instant before) {
        return entityManager.createQuery(
                "DELETE FROM FederationAuditEventEntity a WHERE a.realmId = :realmId AND a.timestamp < :before"
        ).setParameter("realmId", realmId).setParameter("before", before).executeUpdate();
    }
}
