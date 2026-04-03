package com.enterprise.keycloak.federation.enricher;

import lombok.*;

/**
 * Represents a single attribute mapping configuration.
 * Maps a source attribute (from IdP) to a target attribute (in Keycloak user model).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttributeMapping {

    /**
     * JSONPath expression for source attribute (e.g., "$.email", "$.profile.department")
     */
    private String source;

    /**
     * Target attribute name in Keycloak user model
     */
    private String target;

    /**
     * Target type for type conversion (string, number, boolean, array)
     */
    @Builder.Default
    private AttributeType type = AttributeType.STRING;

    /**
     * Default value if source attribute is missing or null
     */
    private Object defaultValue;

    /**
     * Whether this mapping is required (fails if source missing and no default)
     */
    @Builder.Default
    private boolean required = false;

    /**
     * Supported attribute types for type conversion
     */
    public enum AttributeType {
        STRING,
        NUMBER,
        BOOLEAN,
        ARRAY
    }
}
