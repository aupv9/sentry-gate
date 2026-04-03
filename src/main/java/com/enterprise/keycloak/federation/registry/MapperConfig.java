package com.enterprise.keycloak.federation.registry;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Configuration for attribute mapping from IdP to Keycloak user model
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MapperConfig {
    
    /**
     * Mapper name
     */
    private String name;
    
    /**
     * Mapper type (e.g., "attribute-importer", "hardcoded-attribute")
     */
    private String type;
    
    /**
     * Mapper-specific configuration
     */
    private Map<String, Object> config;
}
