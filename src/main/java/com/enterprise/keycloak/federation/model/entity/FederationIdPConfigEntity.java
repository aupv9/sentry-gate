package com.enterprise.keycloak.federation.model.entity;

import com.enterprise.keycloak.federation.model.converter.JsonConverter;
import com.enterprise.keycloak.federation.model.converter.JsonListConverter;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * JPA entity for federation_idp_config table.
 * Stores dynamic IdP configurations with protocol-specific settings.
 */
@Entity
@Table(name = "federation_idp_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FederationIdPConfigEntity {

    @Id
    @Column(name = "id", nullable = false, length = 255)
    private String id;

    @Column(name = "realm_id", nullable = false, length = 255)
    private String realmId;

    @Column(name = "display_name", nullable = false, length = 255)
    private String displayName;

    @Column(name = "protocol", nullable = false, length = 50)
    private String protocol;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "config_json", nullable = false, columnDefinition = "TEXT")
    @Convert(converter = JsonConverter.class)
    private Map<String, Object> config;

    @Column(name = "mappers_json", columnDefinition = "TEXT")
    @Convert(converter = JsonListConverter.class)
    private List<Map<String, Object>> mappers;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    
    @Column(name = "redirect_uri", length = 1024)
    private String redirectUri;
    
    @Column(name = "acs_url", length = 1024)
    private String acsUrl;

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
