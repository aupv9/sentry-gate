package com.enterprise.keycloak.federation.enricher;

import com.enterprise.keycloak.federation.registry.MapperConfig;
import org.jboss.logging.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Factory for creating TokenMapper instances from configuration.
 */
public class TokenMapperFactory {

    private static final Logger logger = Logger.getLogger(TokenMapperFactory.class);

    /**
     * Create TokenMapper from MapperConfig list (from IdP configuration).
     *
     * @param mapperConfigs list of mapper configurations
     * @return configured TokenMapper
     */
    public static TokenMapper fromMapperConfigs(List<Map<String, Object>> mapperConfigs) {
        if (mapperConfigs == null || mapperConfigs.isEmpty()) {
            return new TokenMapper(List.of());
        }

        TokenMapper.Builder builder = TokenMapper.builder();

        for (Map<String, Object> mapperConfig : mapperConfigs) {
            try {
                AttributeMapping mapping = parseMapperConfigFromMap(mapperConfig);
                builder.addMapping(mapping);
            } catch (Exception e) {
                logger.warnf(e, "Failed to parse mapper config: %s", mapperConfig.get("name"));
            }
        }

        return builder.build();
    }

    /**
     * Create TokenMapper from raw mapping configuration map.
     *
     * @param mappingConfig mapping configuration as map
     * @return configured TokenMapper
     */
    @SuppressWarnings("unchecked")
    public static TokenMapper fromMappingConfig(Map<String, Object> mappingConfig) {
        if (mappingConfig == null || mappingConfig.isEmpty()) {
            return new TokenMapper(List.of());
        }

        TokenMapper.Builder builder = TokenMapper.builder();

        // Support array of mappings
        if (mappingConfig.containsKey("mappings")) {
            Object mappingsObj = mappingConfig.get("mappings");
            if (mappingsObj instanceof List) {
                List<Map<String, Object>> mappingsList = (List<Map<String, Object>>) mappingsObj;
                for (Map<String, Object> mappingMap : mappingsList) {
                    try {
                        AttributeMapping mapping = parseMappingMap(mappingMap);
                        builder.addMapping(mapping);
                    } catch (Exception e) {
                        logger.warnf(e, "Failed to parse mapping: %s", mappingMap);
                    }
                }
            }
        }

        return builder.build();
    }

    /**
     * Parse MapperConfig map to AttributeMapping.
     */
    private static AttributeMapping parseMapperConfigFromMap(Map<String, Object> mapperConfig) {
        @SuppressWarnings("unchecked")
        Map<String, Object> config = (Map<String, Object>) mapperConfig.getOrDefault("config", new java.util.HashMap<>());

        String source = getConfigValue(config, "claim", "source");
        String target = getConfigValue(config, "userAttribute", "target");
        String typeStr = getConfigValue(config, "type", "string");
        Object defaultValue = config.get("defaultValue");
        boolean required = Boolean.parseBoolean(getConfigValue(config, "required", "false"));

        AttributeMapping.AttributeType type = parseAttributeType(typeStr);

        return AttributeMapping.builder()
                .source(source)
                .target(target)
                .type(type)
                .defaultValue(defaultValue)
                .required(required)
                .build();
    }

    /**
     * Parse mapping map to AttributeMapping.
     */
    private static AttributeMapping parseMappingMap(Map<String, Object> mappingMap) {
        String source = (String) mappingMap.get("source");
        String target = (String) mappingMap.get("target");
        String typeStr = (String) mappingMap.getOrDefault("type", "string");
        Object defaultValue = mappingMap.get("defaultValue");
        boolean required = Boolean.parseBoolean(String.valueOf(mappingMap.getOrDefault("required", false)));

        if (source == null || target == null) {
            throw new IllegalArgumentException("Mapping must have 'source' and 'target' fields");
        }

        AttributeMapping.AttributeType type = parseAttributeType(typeStr);

        return AttributeMapping.builder()
                .source(source)
                .target(target)
                .type(type)
                .defaultValue(defaultValue)
                .required(required)
                .build();
    }

    /**
     * Get configuration value with fallback keys.
     */
    private static String getConfigValue(Map<String, Object> config, String... keys) {
        for (String key : keys) {
            Object value = config.get(key);
            if (value != null) {
                return String.valueOf(value);
            }
        }
        return null;
    }

    /**
     * Parse attribute type string to enum.
     */
    private static AttributeMapping.AttributeType parseAttributeType(String typeStr) {
        if (typeStr == null) {
            return AttributeMapping.AttributeType.STRING;
        }

        try {
            return AttributeMapping.AttributeType.valueOf(typeStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            logger.warnf("Unknown attribute type: %s, defaulting to STRING", typeStr);
            return AttributeMapping.AttributeType.STRING;
        }
    }

    /**
     * Create a simple TokenMapper with basic email/name mappings.
     *
     * @return TokenMapper with default mappings
     */
    public static TokenMapper createDefault() {
        return TokenMapper.builder()
                .addMapping("$.email", "email", AttributeMapping.AttributeType.STRING)
                .addMapping("$.name", "firstName", AttributeMapping.AttributeType.STRING)
                .addMapping("$.family_name", "lastName", AttributeMapping.AttributeType.STRING)
                .addMapping("$.given_name", "firstName", AttributeMapping.AttributeType.STRING)
                .build();
    }
}
