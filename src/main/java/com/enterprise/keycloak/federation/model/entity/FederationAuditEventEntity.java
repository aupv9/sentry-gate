package com.enterprise.keycloak.federation.model.entity;

import com.enterprise.keycloak.federation.model.converter.JsonConverter;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.Map;

/**
 * JPA entity for federation_audit_event table.
 * Stores audit events for federation operations (optional local storage).
 */
@Entity
@Table(name = "federation_audit_event")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FederationAuditEventEntity {

    @Id
    @Column(name = "id", nullable = false, length = 255)
    private String id;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Column(name = "realm_id", nullable = false, length = 255)
    private String realmId;

    @Column(name = "user_id", length = 255)
    private String userId;

    @Column(name = "client_id", length = 255)
    private String clientId;

    @Column(name = "idp_id", length = 255)
    private String idpId;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "correlation_id", length = 255)
    private String correlationId;

    @Column(name = "details_json", columnDefinition = "TEXT")
    @Convert(converter = JsonConverter.class)
    private Map<String, Object> details;

    @Column(name = "timestamp", nullable = false)
    private Instant timestamp;

    /**
     * JPA lifecycle callback to set timestamp on entity creation.
     */
    @PrePersist
    protected void onCreate() {
        if (this.timestamp == null) {
            this.timestamp = Instant.now();
        }
    }
}
