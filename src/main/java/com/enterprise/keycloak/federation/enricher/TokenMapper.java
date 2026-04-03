package com.enterprise.keycloak.federation.enricher;

import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;
import org.jboss.logging.Logger;

import java.util.*;

/**
 * Token Mapper for transforming IdP-specific attributes to Keycloak user model.
 * Supports JSONPath expressions, type conversion, and default values.
 */
public class TokenMapper {

    private static final Logger logger = Logger.getLogger(TokenMapper.class);

    private final List<AttributeMapping> mappings;

    public TokenMapper(List<AttributeMapping> mappings) {
        this.mappings = mappings != null ? mappings : Collections.emptyList();
    }

    /**
     * Map attributes from IdP response to Keycloak user attributes.
     *
     * @param sourceAttributes the source attributes from IdP (can be nested JSON structure)
     * @return mapped attributes as flat key-value pairs
     * @throws MappingException if required mapping fails
     */
    public Map<String, Object> mapAttributes(Map<String, Object> sourceAttributes) {
        if (sourceAttributes == null) {
            sourceAttributes = Collections.emptyMap();
        }

        Map<String, Object> result = new HashMap<>();

        for (AttributeMapping mapping : mappings) {
            try {
                Object value = extractValue(sourceAttributes, mapping);
                if (value != null) {
                    Object convertedValue = convertType(value, mapping.getType());
                    result.put(mapping.getTarget(), convertedValue);
                    logger.debugf("Mapped attribute: %s -> %s = %s", mapping.getSource(), mapping.getTarget(), convertedValue);
                } else if (mapping.getDefaultValue() != null) {
                    Object convertedDefault = convertType(mapping.getDefaultValue(), mapping.getType());
                    result.put(mapping.getTarget(), convertedDefault);
                    logger.debugf("Using default value for %s: %s", mapping.getTarget(), convertedDefault);
                } else if (mapping.isRequired()) {
                    throw new MappingException("Required attribute mapping failed: " + mapping.getSource() + " -> " + mapping.getTarget());
                }
            } catch (MappingException e) {
                throw e;
            } catch (Exception e) {
                if (mapping.isRequired()) {
                    throw new MappingException("Failed to map required attribute: " + mapping.getSource(), e);
                }
                logger.warnf(e, "Failed to map optional attribute: %s", mapping.getSource());
            }
        }

        return result;
    }

    /**
     * Extract value from source attributes using JSONPath expression.
     *
     * @param sourceAttributes the source attributes
     * @param mapping          the attribute mapping configuration
     * @return extracted value or null if not found
     */
    private Object extractValue(Map<String, Object> sourceAttributes, AttributeMapping mapping) {
        String source = mapping.getSource();

        // Handle simple attribute names (no JSONPath)
        if (!source.startsWith("$")) {
            return sourceAttributes.get(source);
        }

        // Handle JSONPath expressions
        try {
            return JsonPath.read(sourceAttributes, source);
        } catch (PathNotFoundException e) {
            logger.debugf("JSONPath not found: %s", source);
            return null;
        } catch (Exception e) {
            logger.warnf(e, "Error evaluating JSONPath: %s", source);
            return null;
        }
    }

    /**
     * Convert value to target type.
     *
     * @param value      the value to convert
     * @param targetType the target type
     * @return converted value
     * @throws MappingException if conversion fails
     */
    private Object convertType(Object value, AttributeMapping.AttributeType targetType) {
        if (value == null) {
            return null;
        }

        try {
            switch (targetType) {
                case STRING:
                    return convertToString(value);
                case NUMBER:
                    return convertToNumber(value);
                case BOOLEAN:
                    return convertToBoolean(value);
                case ARRAY:
                    return convertToArray(value);
                default:
                    return value;
            }
        } catch (Exception e) {
            throw new MappingException("Type conversion failed for value: " + value + " to type: " + targetType, e);
        }
    }

    /**
     * Convert value to string.
     */
    private String convertToString(Object value) {
        if (value instanceof String) {
            return (String) value;
        }
        return String.valueOf(value);
    }

    /**
     * Convert value to number.
     */
    private Number convertToNumber(Object value) {
        if (value instanceof Number) {
            return (Number) value;
        }
        if (value instanceof String) {
            String str = (String) value;
            if (str.contains(".")) {
                return Double.parseDouble(str);
            } else {
                return Long.parseLong(str);
            }
        }
        throw new MappingException("Cannot convert to number: " + value);
    }

    /**
     * Convert value to boolean.
     */
    private Boolean convertToBoolean(Object value) {
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value instanceof String) {
            String str = ((String) value).toLowerCase();
            return "true".equals(str) || "yes".equals(str) || "1".equals(str);
        }
        if (value instanceof Number) {
            return ((Number) value).intValue() != 0;
        }
        throw new MappingException("Cannot convert to boolean: " + value);
    }

    /**
     * Convert value to array/list.
     */
    @SuppressWarnings("unchecked")
    private List<Object> convertToArray(Object value) {
        if (value instanceof List) {
            return (List<Object>) value;
        }
        if (value instanceof Object[]) {
            return Arrays.asList((Object[]) value);
        }
        if (value instanceof String) {
            // Split comma-separated string
            String str = (String) value;
            return Arrays.asList(str.split(",\\s*"));
        }
        // Wrap single value in list
        return Collections.singletonList(value);
    }

    /**
     * Get the configured mappings.
     *
     * @return list of attribute mappings
     */
    public List<AttributeMapping> getMappings() {
        return Collections.unmodifiableList(mappings);
    }

    /**
     * Builder for creating TokenMapper instances.
     */
    public static class Builder {
        private final List<AttributeMapping> mappings = new ArrayList<>();

        public Builder addMapping(AttributeMapping mapping) {
            this.mappings.add(mapping);
            return this;
        }

        public Builder addMapping(String source, String target) {
            return addMapping(AttributeMapping.builder()
                    .source(source)
                    .target(target)
                    .build());
        }

        public Builder addMapping(String source, String target, AttributeMapping.AttributeType type) {
            return addMapping(AttributeMapping.builder()
                    .source(source)
                    .target(target)
                    .type(type)
                    .build());
        }

        public Builder addMapping(String source, String target, AttributeMapping.AttributeType type, Object defaultValue) {
            return addMapping(AttributeMapping.builder()
                    .source(source)
                    .target(target)
                    .type(type)
                    .defaultValue(defaultValue)
                    .build());
        }

        public TokenMapper build() {
            return new TokenMapper(mappings);
        }
    }

    /**
     * Create a new builder instance.
     *
     * @return new builder
     */
    public static Builder builder() {
        return new Builder();
    }
}
