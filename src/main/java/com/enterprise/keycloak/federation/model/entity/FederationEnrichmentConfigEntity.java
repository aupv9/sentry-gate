package com.enterprise.keycloak.federation.model.entity;

import com.enterprise.keycloak.federation.model.converter.JsonConverter;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.Map;

/**
 * JPA entity for federation_enrichment_config table.
 * Stores configuration for external API enrichment of user claims.
 */
@Entity
@Table(name = "federation_enrichment_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FederationEnrichmentConfigEntity {

    @Id
    @Column(name = "id", nullable = false, length = 255)
    private String id;

    @Column(name = "realm_id", nullable = false, length = 255)
    private String realmId;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "url", nullable = false, length = 1024)
    private String url;

    @Column(name = "method", nullable = false, length = 10)
    private String method;

    @Column(name = "timeout_ms", nullable = false)
    private int timeoutMs = 3000;

    @Column(name = "headers_json", columnDefinition = "TEXT")
    @Convert(converter = JsonConverter.class)
    private Map<String, Object> headers;

    @Column(name = "mapping_json", nullable = false, columnDefinition = "TEXT")
    @Convert(converter = JsonConverter.class)
    private Map<String, Object> mapping;

    @Column(name = "optional", nullable = false)
    private boolean optional = true;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * JPA lifecycle callback to set timestamps on entity creation.
     */
    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    /**
     * JPA lifecycle callback to update timestamp on entity modification.
     */
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
