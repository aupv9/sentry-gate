package com.enterprise.keycloak.federation.registry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Validator for IdP configuration
 * Implements JSON Schema-like validation for OIDC, SAML, and LDAP configurations
 */
public class IdPConfigValidator {
    
    private static final Logger logger = LoggerFactory.getLogger(IdPConfigValidator.class);
    
    // Regex patterns for validation
    private static final Pattern ID_PATTERN = Pattern.compile("^[a-zA-Z0-9-_]+$");
    private static final Pattern LDAP_DN_PATTERN = Pattern.compile("^([a-zA-Z]+=.+)(,\\s*[a-zA-Z]+=.+)*$");
    
    // SSRF prevention - blocked schemes and hosts
    private static final List<String> BLOCKED_SCHEMES = List.of("file", "ftp", "gopher", "data");
    private static final List<String> BLOCKED_HOSTS = List.of(
        "localhost", "127.0.0.1", "0.0.0.0", "::1",
        "169.254.169.254", // AWS metadata
        "metadata.google.internal" // GCP metadata
    );
    
    /**
     * Validate IdP configuration request
     */
    public void validate(IdPConfigRequest request) throws ValidationException {
        List<ValidationException.ValidationError> errors = new ArrayList<>();
        
        // Validate ID format if provided
        if (request.getId() != null && !request.getId().isEmpty()) {
            if (!ID_PATTERN.matcher(request.getId()).matches()) {
                errors.add(new ValidationException.ValidationError(
                    "id",
                    "ID must contain only alphanumeric characters, hyphens, and underscores",
                    request.getId()
                ));
            }
        }
        
        // Validate display name
        if (request.getDisplayName() == null || request.getDisplayName().trim().isEmpty()) {
            errors.add(new ValidationException.ValidationError(
                "displayName",
                "Display name is required"
            ));
        }
        
        // Validate protocol
        if (request.getProtocol() == null) {
            errors.add(new ValidationException.ValidationError(
                "protocol",
                "Protocol is required (OIDC, SAML, or LDAP)"
            ));
        } else {
            // Validate protocol-specific configuration
            validateProtocolConfig(request.getProtocol(), request.getConfig(), errors);
        }
        
        // Validate mappers if provided
        if (request.getMappers() != null && !request.getMappers().isEmpty()) {
            // Basic validation - mappers should be list of maps with required fields
            for (int i = 0; i < request.getMappers().size(); i++) {
                Map<String, Object> mapper = request.getMappers().get(i);
                if (!mapper.containsKey("name") || mapper.get("name") == null) {
                    errors.add(new ValidationException.ValidationError(
                        "mappers[" + i + "].name",
                        "Mapper name is required"
                    ));
                }
                if (!mapper.containsKey("type") || mapper.get("type") == null) {
                    errors.add(new ValidationException.ValidationError(
                        "mappers[" + i + "].type",
                        "Mapper type is required"
                    ));
                }
            }
        }
        
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }
    
    /**
     * Validate protocol-specific configuration
     */
    private void validateProtocolConfig(String protocol, Map<String, Object> config, 
                                       List<ValidationException.ValidationError> errors) {
        if (config == null || config.isEmpty()) {
            errors.add(new ValidationException.ValidationError(
                "config",
                "Configuration is required for " + protocol + " protocol"
            ));
            return;
        }
        
        switch (protocol.toUpperCase()) {
            case "OIDC":
                validateOidcConfig(config, errors);
                break;
            case "SAML":
                validateSamlConfig(config, errors);
                break;
            case "LDAP":
                validateLdapConfig(config, errors);
                break;
        }
    }
    
    /**
     * Validate OIDC configuration
     */
    private void validateOidcConfig(Map<String, Object> config, 
                                    List<ValidationException.ValidationError> errors) {
        // Required fields
        validateRequiredField(config, "authorizationUrl", errors);
        validateRequiredField(config, "tokenUrl", errors);
        validateRequiredField(config, "clientId", errors);
        
        // Validate URLs
        validateUrl(config, "authorizationUrl", errors);
        validateUrl(config, "tokenUrl", errors);
        
        // Optional but validate if present
        if (config.containsKey("userInfoUrl")) {
            validateUrl(config, "userInfoUrl", errors);
        }
        if (config.containsKey("jwksUrl")) {
            validateUrl(config, "jwksUrl", errors);
        }
        if (config.containsKey("issuer")) {
            validateUrl(config, "issuer", errors);
        }
        if (config.containsKey("logoutUrl")) {
            validateUrl(config, "logoutUrl", errors);
        }
    }
    
    /**
     * Validate SAML configuration
     */
    private void validateSamlConfig(Map<String, Object> config, 
                                    List<ValidationException.ValidationError> errors) {
        // Required fields
        validateRequiredField(config, "singleSignOnServiceUrl", errors);
        validateRequiredField(config, "entityId", errors);
        
        // Validate URLs
        validateUrl(config, "singleSignOnServiceUrl", errors);
        
        // Optional but validate if present
        if (config.containsKey("singleLogoutServiceUrl")) {
            validateUrl(config, "singleLogoutServiceUrl", errors);
        }
        if (config.containsKey("metadataUrl")) {
            validateUrl(config, "metadataUrl", errors);
        }
        
        // Validate signing certificate if provided
        if (config.containsKey("signingCertificate")) {
            String cert = (String) config.get("signingCertificate");
            if (cert == null || cert.trim().isEmpty()) {
                errors.add(new ValidationException.ValidationError(
                    "config.signingCertificate",
                    "Signing certificate cannot be empty if provided"
                ));
            }
        }
    }
    
    /**
     * Validate LDAP configuration
     */
    private void validateLdapConfig(Map<String, Object> config, 
                                    List<ValidationException.ValidationError> errors) {
        // Required fields
        validateRequiredField(config, "connectionUrl", errors);
        validateRequiredField(config, "usersDn", errors);
        validateRequiredField(config, "bindDn", errors);
        validateRequiredField(config, "bindCredential", errors);
        
        // Validate LDAP URL
        if (config.containsKey("connectionUrl")) {
            String url = (String) config.get("connectionUrl");
            if (url != null && !url.startsWith("ldap://") && !url.startsWith("ldaps://")) {
                errors.add(new ValidationException.ValidationError(
                    "config.connectionUrl",
                    "LDAP connection URL must start with ldap:// or ldaps://",
                    url
                ));
            }
        }
        
        // Validate DN format
        if (config.containsKey("usersDn")) {
            validateDn(config, "usersDn", errors);
        }
        if (config.containsKey("bindDn")) {
            validateDn(config, "bindDn", errors);
        }
    }
    
    /**
     * Validate required field exists and is not empty
     */
    private void validateRequiredField(Map<String, Object> config, String field, 
                                      List<ValidationException.ValidationError> errors) {
        if (!config.containsKey(field) || config.get(field) == null) {
            errors.add(new ValidationException.ValidationError(
                "config." + field,
                "Field '" + field + "' is required"
            ));
        } else {
            Object value = config.get(field);
            if (value instanceof String && ((String) value).trim().isEmpty()) {
                errors.add(new ValidationException.ValidationError(
                    "config." + field,
                    "Field '" + field + "' cannot be empty"
                ));
            }
        }
    }
    
    /**
     * Validate URL format and prevent SSRF attacks
     */
    private void validateUrl(Map<String, Object> config, String field, 
                            List<ValidationException.ValidationError> errors) {
        if (!config.containsKey(field)) {
            return;
        }
        
        Object value = config.get(field);
        if (!(value instanceof String)) {
            errors.add(new ValidationException.ValidationError(
                "config." + field,
                "Field '" + field + "' must be a string"
            ));
            return;
        }
        
        String urlString = (String) value;
        if (urlString.trim().isEmpty()) {
            return; // Empty is handled by required field validation
        }
        
        try {
            URL url = new URL(urlString);
            
            // Check for blocked schemes
            String scheme = url.getProtocol().toLowerCase();
            if (BLOCKED_SCHEMES.contains(scheme)) {
                errors.add(new ValidationException.ValidationError(
                    "config." + field,
                    "URL scheme '" + scheme + "' is not allowed for security reasons",
                    urlString
                ));
                return;
            }
            
            // Check for blocked hosts (SSRF prevention)
            String host = url.getHost().toLowerCase();
            for (String blockedHost : BLOCKED_HOSTS) {
                if (host.equals(blockedHost) || host.endsWith("." + blockedHost)) {
                    errors.add(new ValidationException.ValidationError(
                        "config." + field,
                        "URL host '" + host + "' is not allowed for security reasons (SSRF prevention)",
                        urlString
                    ));
                    return;
                }
            }
            
            // Check for private IP ranges (basic check)
            if (host.startsWith("10.") || host.startsWith("192.168.") || 
                host.matches("172\\.(1[6-9]|2[0-9]|3[0-1])\\..*")) {
                logger.warn("URL contains private IP address: {}", urlString);
                // Note: We log but don't block as some deployments may legitimately use private IPs
            }
            
        } catch (MalformedURLException e) {
            errors.add(new ValidationException.ValidationError(
                "config." + field,
                "Invalid URL format: " + e.getMessage(),
                urlString
            ));
        }
    }
    
    /**
     * Validate LDAP DN format
     */
    private void validateDn(Map<String, Object> config, String field, 
                           List<ValidationException.ValidationError> errors) {
        Object value = config.get(field);
        if (!(value instanceof String)) {
            errors.add(new ValidationException.ValidationError(
                "config." + field,
                "Field '" + field + "' must be a string"
            ));
            return;
        }
        
        String dn = (String) value;
        if (!dn.trim().isEmpty() && !LDAP_DN_PATTERN.matcher(dn).matches()) {
            errors.add(new ValidationException.ValidationError(
                "config." + field,
                "Invalid LDAP DN format",
                dn
            ));
        }
    }
    
    /**
     * Validate mapper configurations
     */
    private void validateMappers(List<MapperConfig> mappers, 
                                List<ValidationException.ValidationError> errors) {
        for (int i = 0; i < mappers.size(); i++) {
            MapperConfig mapper = mappers.get(i);
            String prefix = "mappers[" + i + "]";
            
            if (mapper.getName() == null || mapper.getName().trim().isEmpty()) {
                errors.add(new ValidationException.ValidationError(
                    prefix + ".name",
                    "Mapper name is required"
                ));
            }
            
            if (mapper.getType() == null || mapper.getType().trim().isEmpty()) {
                errors.add(new ValidationException.ValidationError(
                    prefix + ".type",
                    "Mapper type is required"
                ));
            }
            
            if (mapper.getConfig() == null || mapper.getConfig().isEmpty()) {
                errors.add(new ValidationException.ValidationError(
                    prefix + ".config",
                    "Mapper configuration is required"
                ));
            }
        }
    }
}
