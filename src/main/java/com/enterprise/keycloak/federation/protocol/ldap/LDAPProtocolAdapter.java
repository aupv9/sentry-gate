package com.enterprise.keycloak.federation.protocol.ldap;

import com.enterprise.keycloak.federation.protocol.*;
import com.enterprise.keycloak.federation.registry.IdPConfig;
import com.enterprise.keycloak.federation.router.AuthenticationContext;
import com.unboundid.ldap.sdk.*;
import com.unboundid.util.ssl.SSLUtil;
import com.unboundid.util.ssl.TrustAllTrustManager;
import com.unboundid.util.ssl.TrustStoreTrustManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLSocketFactory;
import java.io.File;
import java.util.*;

/**
 * LDAP protocol adapter implementing bind authentication and user search.
 * Supports connection pooling, TLS/SSL, and failover to secondary servers.
 */
public class LDAPProtocolAdapter implements ProtocolAdapter {
    
    private static final Logger logger = LoggerFactory.getLogger(LDAPProtocolAdapter.class);
    private static final String PROTOCOL_TYPE = "ldap";
    private static final int DEFAULT_POOL_SIZE = 10;
    private static final int DEFAULT_TIMEOUT_MS = 5000;
    private static final int DEFAULT_CONNECT_TIMEOUT_MS = 5000;
    private static final int DEFAULT_RESPONSE_TIMEOUT_MS = 5000;
    
    private final Map<String, LDAPConnectionPool> connectionPools;
    
    public LDAPProtocolAdapter() {
        this.connectionPools = new HashMap<>();
    }
    
    @Override
    public AuthenticationResult authenticate(AuthenticationContext context, IdPConfig idpConfig) throws ProtocolException {
        LDAPConnection connection = null;
        try {
            logger.debug("Starting LDAP authentication for IdP: {}", idpConfig.getId());
            
            // Get connection pool
            LDAPConnectionPool pool = getConnectionPool(idpConfig);
            connection = pool.getConnection();
            
            // Extract username from context
            String username = extractUsername(context);
            if (username == null) {
                throw new ProtocolException(PROTOCOL_TYPE, "NO_USERNAME", "Username not provided");
            }
            
            // Search for user DN
            String userDN = searchUserDN(connection, username, idpConfig);
            if (userDN == null) {
                return AuthenticationResult.builder()
                        .success(false)
                        .errorMessage("User not found")
                        .build();
            }
            
            // Attempt bind with user credentials
            // Note: In real implementation, password would come from authentication flow
            // For now, we'll return a placeholder result
            
            return AuthenticationResult.builder()
                    .success(false)
                    .errorMessage("LDAP bind requires user password - not available in this context")
                    .build();
                    
        } catch (LDAPException e) {
            logger.error("LDAP authentication failed for IdP: {}", idpConfig.getId(), e);
            throw new ProtocolException(PROTOCOL_TYPE, "AUTH_FAILED", "LDAP authentication failed", e);
        } finally {
            if (connection != null) {
                try {
                    getConnectionPool(idpConfig).releaseConnection(connection);
                } catch (Exception e) {
                    logger.warn("Failed to release LDAP connection", e);
                }
            }
        }
    }
    
    @Override
    public UserProfile getUserProfile(String accessToken, IdPConfig idpConfig) throws ProtocolException {
        // For LDAP, accessToken is actually the user DN
        return getUserProfileByDN(accessToken, idpConfig);
    }
    
    @Override
    public void validateToken(String token, IdPConfig idpConfig) throws ProtocolException {
        // LDAP doesn't use tokens - validation not applicable
        throw new ProtocolException(PROTOCOL_TYPE, "NOT_SUPPORTED", 
                "LDAP does not support token validation");
    }
    
    @Override
    public String getProtocolType() {
        return PROTOCOL_TYPE;
    }
    
    /**
     * Authenticate user with bind operation.
     */
    public AuthenticationResult authenticateWithBind(String username, String password, IdPConfig idpConfig) 
            throws ProtocolException {
        LDAPConnection connection = null;
        try {
            logger.debug("Authenticating user {} via LDAP bind for IdP: {}", username, idpConfig.getId());
            
            // Get connection pool
            LDAPConnectionPool pool = getConnectionPool(idpConfig);
            connection = pool.getConnection();
            
            // Search for user DN
            String userDN = searchUserDN(connection, username, idpConfig);
            if (userDN == null) {
                return AuthenticationResult.builder()
                        .success(false)
                        .errorMessage("User not found")
                        .build();
            }
            
            // Attempt bind with user credentials
            BindResult bindResult = connection.bind(userDN, password);
            
            if (bindResult.getResultCode() == ResultCode.SUCCESS) {
                // Fetch user attributes
                UserProfile profile = getUserProfileByDN(userDN, idpConfig);
                
                return AuthenticationResult.builder()
                        .success(true)
                        .userId(profile.getUserId())
                        .attributes(profile.getAttributes())
                        .build();
            } else {
                return AuthenticationResult.builder()
                        .success(false)
                        .errorMessage("Authentication failed: " + bindResult.getResultCode())
                        .build();
            }
            
        } catch (LDAPException e) {
            logger.error("LDAP bind authentication failed for user: {}", username, e);
            throw new ProtocolException(PROTOCOL_TYPE, "BIND_FAILED", "LDAP bind failed", e);
        } finally {
            if (connection != null) {
                try {
                    getConnectionPool(idpConfig).releaseConnection(connection);
                } catch (Exception e) {
                    logger.warn("Failed to release LDAP connection", e);
                }
            }
        }
    }
    
    /**
     * Get user profile by DN.
     */
    private UserProfile getUserProfileByDN(String userDN, IdPConfig idpConfig) throws ProtocolException {
        LDAPConnection connection = null;
        try {
            LDAPConnectionPool pool = getConnectionPool(idpConfig);
            connection = pool.getConnection();
            
            // Get attributes to retrieve
            String[] attributes = getAttributesToRetrieve(idpConfig);
            
            // Search for user entry
            SearchResultEntry entry = connection.getEntry(userDN, attributes);
            if (entry == null) {
                throw new ProtocolException(PROTOCOL_TYPE, "USER_NOT_FOUND", "User entry not found");
            }
            
            return mapEntryToUserProfile(entry, idpConfig);
            
        } catch (LDAPException e) {
            logger.error("Failed to retrieve user profile for DN: {}", userDN, e);
            throw new ProtocolException(PROTOCOL_TYPE, "PROFILE_ERROR", "Failed to retrieve user profile", e);
        } finally {
            if (connection != null) {
                try {
                    getConnectionPool(idpConfig).releaseConnection(connection);
                } catch (Exception e) {
                    logger.warn("Failed to release LDAP connection", e);
                }
            }
        }
    }
    
    /**
     * Search for user DN by username.
     */
    private String searchUserDN(LDAPConnection connection, String username, IdPConfig idpConfig) 
            throws ProtocolException {
        try {
            Map<String, Object> config = idpConfig.getConfig();
            
            String baseDN = (String) config.getOrDefault("baseDN", "");
            String userSearchFilter = (String) config.getOrDefault("userSearchFilter", "(uid={0})");
            String searchFilter = userSearchFilter.replace("{0}", username);
            
            SearchRequest searchRequest = new SearchRequest(
                    baseDN,
                    SearchScope.SUB,
                    searchFilter,
                    "dn"
            );
            
            SearchResult searchResult = connection.search(searchRequest);
            
            if (searchResult.getEntryCount() == 0) {
                logger.debug("User not found: {}", username);
                return null;
            }
            
            if (searchResult.getEntryCount() > 1) {
                logger.warn("Multiple users found for username: {}", username);
            }
            
            return searchResult.getSearchEntries().get(0).getDN();
            
        } catch (LDAPException e) {
            logger.error("User search failed for username: {}", username, e);
            throw new ProtocolException(PROTOCOL_TYPE, "SEARCH_FAILED", "User search failed", e);
        }
    }
    
    /**
     * Map LDAP entry to UserProfile.
     */
    private UserProfile mapEntryToUserProfile(SearchResultEntry entry, IdPConfig idpConfig) {
        UserProfile.Builder builder = UserProfile.builder();
        Map<String, Object> attributes = new HashMap<>();
        
        // Get attribute mappings from config
        Map<String, Object> config = idpConfig.getConfig();
        @SuppressWarnings("unchecked")
        Map<String, String> attributeMapping = (Map<String, String>) config.getOrDefault(
                "attributeMapping", getDefaultAttributeMapping());
        
        // Map standard attributes
        String uidAttr = attributeMapping.getOrDefault("userId", "uid");
        if (entry.hasAttribute(uidAttr)) {
            builder.userId(entry.getAttributeValue(uidAttr));
        }
        
        String usernameAttr = attributeMapping.getOrDefault("username", "uid");
        if (entry.hasAttribute(usernameAttr)) {
            builder.username(entry.getAttributeValue(usernameAttr));
        }
        
        String emailAttr = attributeMapping.getOrDefault("email", "mail");
        if (entry.hasAttribute(emailAttr)) {
            builder.email(entry.getAttributeValue(emailAttr));
        }
        
        String firstNameAttr = attributeMapping.getOrDefault("firstName", "givenName");
        if (entry.hasAttribute(firstNameAttr)) {
            builder.firstName(entry.getAttributeValue(firstNameAttr));
        }
        
        String lastNameAttr = attributeMapping.getOrDefault("lastName", "sn");
        if (entry.hasAttribute(lastNameAttr)) {
            builder.lastName(entry.getAttributeValue(lastNameAttr));
        }
        
        String groupsAttr = attributeMapping.getOrDefault("groups", "memberOf");
        if (entry.hasAttribute(groupsAttr)) {
            String[] groups = entry.getAttributeValues(groupsAttr);
            builder.groups(Arrays.asList(groups));
        }
        
        // Add all attributes
        for (Attribute attribute : entry.getAttributes()) {
            String name = attribute.getName();
            String[] values = attribute.getValues();
            
            if (values.length == 1) {
                attributes.put(name, values[0]);
            } else {
                attributes.put(name, Arrays.asList(values));
            }
        }
        
        builder.attributes(attributes);
        
        return builder.build();
    }
    
    /**
     * Get or create connection pool for IdP with failover support.
     */
    private synchronized LDAPConnectionPool getConnectionPool(IdPConfig idpConfig) throws ProtocolException {
        String idpId = idpConfig.getId();
        
        if (connectionPools.containsKey(idpId)) {
            return connectionPools.get(idpId);
        }
        
        try {
            Map<String, Object> config = idpConfig.getConfig();
            
            int poolSize = getIntConfig(config, "poolSize", DEFAULT_POOL_SIZE);
            int connectTimeout = getIntConfig(config, "connectTimeoutMs", DEFAULT_CONNECT_TIMEOUT_MS);
            int responseTimeout = getIntConfig(config, "responseTimeoutMs", DEFAULT_RESPONSE_TIMEOUT_MS);
            
            // Configure connection options
            LDAPConnectionOptions connectionOptions = new LDAPConnectionOptions();
            connectionOptions.setConnectTimeoutMillis(connectTimeout);
            connectionOptions.setResponseTimeoutMillis(responseTimeout);
            connectionOptions.setAutoReconnect(true);
            connectionOptions.setFollowReferrals(getBooleanConfig(config, "followReferrals", false));
            
            // Get SSL socket factory if TLS is enabled
            SSLSocketFactory sslSocketFactory = null;
            boolean useTLS = getBooleanConfig(config, "useTLS", false);
            if (useTLS) {
                sslSocketFactory = createSSLSocketFactory(config);
            }
            
            // Get primary and failover servers
            List<ServerConfig> servers = parseServerConfigs(config);
            if (servers.isEmpty()) {
                throw new ProtocolException(PROTOCOL_TYPE, "NO_SERVERS", 
                        "No LDAP servers configured");
            }
            
            String bindDN = (String) config.get("bindDN");
            String bindPassword = (String) config.get("bindPassword");
            
            LDAPConnectionPool pool;
            
            if (servers.size() == 1) {
                // Single server - no failover
                ServerConfig server = servers.get(0);
                LDAPConnection connection = createConnection(
                        server, bindDN, bindPassword, sslSocketFactory, connectionOptions);
                pool = new LDAPConnectionPool(connection, poolSize);
                logger.info("Created LDAP connection pool for IdP: {} with single server {}:{}", 
                        idpId, server.host, server.port);
            } else {
                // Multiple servers - use failover set
                ServerSet serverSet = createFailoverServerSet(
                        servers, bindDN, bindPassword, sslSocketFactory, connectionOptions);
                com.unboundid.ldap.sdk.BindRequest bindRequest = 
                    new com.unboundid.ldap.sdk.SimpleBindRequest(bindDN, bindPassword);
                pool = new LDAPConnectionPool(serverSet, bindRequest, poolSize);
                logger.info("Created LDAP connection pool for IdP: {} with {} failover servers", 
                        idpId, servers.size());
            }
            
            // Configure pool settings
            pool.setMaxConnectionAgeMillis(getLongConfig(config, "maxConnectionAgeMs", 3600000L)); // 1 hour
            pool.setMaxWaitTimeMillis(DEFAULT_TIMEOUT_MS);
            pool.setCreateIfNecessary(true);
            // Note: setMaxDefunctReplacementConnectionAge may not be available in all LDAP SDK versions
            // pool.setMaxDefunctReplacementConnectionAge(300000L); // 5 minutes
            
            // Configure health check
            int healthCheckIntervalMs = getIntConfig(config, "healthCheckIntervalMs", 60000);
            if (healthCheckIntervalMs > 0) {
                pool.setHealthCheck(new GetEntryLDAPConnectionPoolHealthCheck(
                        "", // Root DSE
                        healthCheckIntervalMs,
                        true, // invokeOnCreate
                        true, // invokeAfterAuthentication
                        true, // invokeOnCheckout
                        true, // invokeOnRelease
                        true  // invokeForBackgroundChecks
                ));
                logger.debug("Enabled LDAP health check with interval: {}ms", healthCheckIntervalMs);
            }
            
            connectionPools.put(idpId, pool);
            
            logger.info("Created LDAP connection pool for IdP: {} (size: {})", idpId, poolSize);
            
            return pool;
            
        } catch (ProtocolException e) {
            throw e;
        } catch (Exception e) {
            logger.error("Failed to create LDAP connection pool for IdP: {}", idpId, e);
            throw new ProtocolException(PROTOCOL_TYPE, "CONNECTION_ERROR", 
                    "Failed to create LDAP connection pool", e);
        }
    }
    
    /**
     * Create SSL socket factory based on configuration.
     */
    private SSLSocketFactory createSSLSocketFactory(Map<String, Object> config) throws ProtocolException {
        try {
            String trustStorePath = (String) config.get("trustStorePath");
            String trustStorePassword = (String) config.get("trustStorePassword");
            String trustStoreType = (String) config.getOrDefault("trustStoreType", "JKS");
            boolean trustAll = getBooleanConfig(config, "trustAllCertificates", false);
            
            SSLUtil sslUtil;
            
            if (trustAll) {
                logger.warn("Using TrustAllTrustManager - this is insecure and should only be used for testing");
                sslUtil = new SSLUtil(new TrustAllTrustManager());
            } else if (trustStorePath != null && !trustStorePath.isEmpty()) {
                // Use custom trust store
                File trustStoreFile = new File(trustStorePath);
                if (!trustStoreFile.exists()) {
                    throw new ProtocolException(PROTOCOL_TYPE, "TRUSTSTORE_NOT_FOUND", 
                            "Trust store file not found: " + trustStorePath);
                }
                
                char[] password = trustStorePassword != null ? trustStorePassword.toCharArray() : null;
                sslUtil = new SSLUtil(new TrustStoreTrustManager(
                        trustStoreFile, password, trustStoreType, true));
                logger.debug("Using custom trust store: {}", trustStorePath);
            } else {
                // Use JVM default trust store
                sslUtil = new SSLUtil();
                logger.debug("Using JVM default trust store");
            }
            
            return sslUtil.createSSLSocketFactory();
            
        } catch (ProtocolException e) {
            throw e;
        } catch (Exception e) {
            logger.error("Failed to create SSL socket factory", e);
            throw new ProtocolException(PROTOCOL_TYPE, "SSL_ERROR", 
                    "Failed to create SSL socket factory", e);
        }
    }
    
    /**
     * Parse server configurations from config.
     * Supports both single server and multiple servers for failover.
     */
    private List<ServerConfig> parseServerConfigs(Map<String, Object> config) {
        List<ServerConfig> servers = new ArrayList<>();
        
        // Check for single server config (legacy format)
        String host = (String) config.get("host");
        if (host != null && !host.isEmpty()) {
            int port = getIntConfig(config, "port", 389);
            servers.add(new ServerConfig(host, port, true));
        }
        
        // Check for multiple servers config
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> serversList = (List<Map<String, Object>>) config.get("servers");
        if (serversList != null && !serversList.isEmpty()) {
            for (Map<String, Object> serverConfig : serversList) {
                String serverHost = (String) serverConfig.get("host");
                int serverPort = getIntConfig(serverConfig, "port", 389);
                boolean primary = getBooleanConfig(serverConfig, "primary", false);
                
                if (serverHost != null && !serverHost.isEmpty()) {
                    servers.add(new ServerConfig(serverHost, serverPort, primary));
                }
            }
        }
        
        // Sort servers - primary servers first
        servers.sort((a, b) -> Boolean.compare(b.primary, a.primary));
        
        return servers;
    }
    
    /**
     * Create failover server set for multiple LDAP servers.
     */
    private ServerSet createFailoverServerSet(List<ServerConfig> servers, String bindDN, 
                                               String bindPassword, SSLSocketFactory sslSocketFactory,
                                               LDAPConnectionOptions connectionOptions) throws LDAPException {
        
        // Create server sets for each server
        List<ServerSet> serverSets = new ArrayList<>();
        for (ServerConfig server : servers) {
            SingleServerSet serverSet = new SingleServerSet(
                    server.host, server.port, sslSocketFactory, connectionOptions);
            serverSets.add(serverSet);
        }
        
        // Create failover server set
        // This will try servers in order and fail over to the next if one is unavailable
        FailoverServerSet failoverSet = new FailoverServerSet(
                serverSets.toArray(new ServerSet[0]));
        
        logger.debug("Created failover server set with {} servers", servers.size());
        
        return failoverSet;
    }
    
    /**
     * Create a single LDAP connection.
     */
    private LDAPConnection createConnection(ServerConfig server, String bindDN, String bindPassword,
                                             SSLSocketFactory sslSocketFactory, 
                                             LDAPConnectionOptions connectionOptions) throws LDAPException {
        
        LDAPConnection connection;
        
        if (sslSocketFactory != null) {
            connection = new LDAPConnection(sslSocketFactory, connectionOptions, 
                    server.host, server.port);
        } else {
            connection = new LDAPConnection(connectionOptions, server.host, server.port);
        }
        
        // Bind with service account if credentials provided
        if (bindDN != null && !bindDN.isEmpty()) {
            connection.bind(bindDN, bindPassword);
        }
        
        return connection;
    }
    
    /**
     * Helper method to get integer config value with default.
     */
    private int getIntConfig(Map<String, Object> config, String key, int defaultValue) {
        Object value = config.get(key);
        if (value instanceof Integer) {
            return (Integer) value;
        } else if (value instanceof String) {
            try {
                return Integer.parseInt((String) value);
            } catch (NumberFormatException e) {
                logger.warn("Invalid integer value for {}: {}, using default: {}", key, value, defaultValue);
                return defaultValue;
            }
        }
        return defaultValue;
    }
    
    /**
     * Helper method to get long config value with default.
     */
    private long getLongConfig(Map<String, Object> config, String key, long defaultValue) {
        Object value = config.get(key);
        if (value instanceof Long) {
            return (Long) value;
        } else if (value instanceof Integer) {
            return ((Integer) value).longValue();
        } else if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException e) {
                logger.warn("Invalid long value for {}: {}, using default: {}", key, value, defaultValue);
                return defaultValue;
            }
        }
        return defaultValue;
    }
    
    /**
     * Helper method to get boolean config value with default.
     */
    private boolean getBooleanConfig(Map<String, Object> config, String key, boolean defaultValue) {
        Object value = config.get(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        } else if (value instanceof String) {
            return Boolean.parseBoolean((String) value);
        }
        return defaultValue;
    }
    
    /**
     * Server configuration holder.
     */
    private static class ServerConfig {
        final String host;
        final int port;
        final boolean primary;
        
        ServerConfig(String host, int port, boolean primary) {
            this.host = host;
            this.port = port;
            this.primary = primary;
        }
    }
    
    /**
     * Extract username from authentication context.
     */
    private String extractUsername(AuthenticationContext context) {
        // Try to extract from email
        if (context.getEmailDomain() != null) {
            // This is a simplified extraction - in real implementation,
            // you'd need the full email address
            return null;
        }
        
        // Check headers for username
        Map<String, String> headers = context.getHeaders();
        if (headers != null && headers.containsKey("X-Username")) {
            return headers.get("X-Username");
        }
        
        return null;
    }
    
    /**
     * Get attributes to retrieve from LDAP.
     */
    private String[] getAttributesToRetrieve(IdPConfig idpConfig) {
        Map<String, Object> config = idpConfig.getConfig();
        
        @SuppressWarnings("unchecked")
        List<String> attrs = (List<String>) config.get("attributes");
        
        if (attrs != null && !attrs.isEmpty()) {
            return attrs.toArray(new String[0]);
        }
        
        // Default attributes
        return new String[]{"uid", "cn", "mail", "givenName", "sn", "memberOf"};
    }
    
    /**
     * Get default attribute mapping.
     */
    private Map<String, String> getDefaultAttributeMapping() {
        Map<String, String> mapping = new HashMap<>();
        mapping.put("userId", "uid");
        mapping.put("username", "uid");
        mapping.put("email", "mail");
        mapping.put("firstName", "givenName");
        mapping.put("lastName", "sn");
        mapping.put("groups", "memberOf");
        return mapping;
    }
    
    /**
     * Close all connection pools.
     */
    public void closeAllPools() {
        for (Map.Entry<String, LDAPConnectionPool> entry : connectionPools.entrySet()) {
            try {
                entry.getValue().close();
                logger.info("Closed LDAP connection pool for IdP: {}", entry.getKey());
            } catch (Exception e) {
                logger.warn("Failed to close LDAP connection pool for IdP: {}", entry.getKey(), e);
            }
        }
    }
    
    @Override
    public void close() {
        closeAllPools();
        connectionPools.clear();
    }
}
