package com.enterprise.keycloak.federation.model.entity;

import com.enterprise.keycloak.federation.model.converter.JsonListConverter;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * JPA entity for federation_routing_rule table.
 * Stores routing rules with conditions for IdP selection.
 */
@Entity
@Table(name = "federation_routing_rule")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FederationRoutingRuleEntity {

    @Id
    @Column(name = "id", nullable = false, length = 255)
    private String id;

    @Column(name = "realm_id", nullable = false, length = 255)
    private String realmId;

    @Column(name = "priority", nullable = false)
    private int priority;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "conditions_json", nullable = false, columnDefinition = "TEXT")
    @Convert(converter = JsonListConverter.class)
    private List<Map<String, Object>> conditions;

    @Column(name = "target_idp_id", nullable = false, length = 255)
    private String targetIdpId;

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
