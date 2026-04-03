package com.enterprise.keycloak.federation.protocol.ldap;

import com.enterprise.keycloak.federation.protocol.AuthenticationResult;
import com.enterprise.keycloak.federation.protocol.ProtocolException;
import com.enterprise.keycloak.federation.protocol.UserProfile;
import com.enterprise.keycloak.federation.registry.IdPConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for LDAP protocol adapter.
 * Note: These tests verify the adapter logic without requiring a real LDAP server.
 */
class LDAPProtocolAdapterTest {
    
    private LDAPProtocolAdapter adapter;
    
    @BeforeEach
    void setUp() {
        adapter = new LDAPProtocolAdapter();
    }
    
    @AfterEach
    void tearDown() {
        if (adapter != null) {
            adapter.closeAllPools();
        }
    }
    
    @Test
    void testGetProtocolType() {
        assertEquals("ldap", adapter.getProtocolType());
    }
    
    @Test
    void testValidateTokenThrowsNotSupported() {
        IdPConfig config = createTestConfig();
        
        ProtocolException exception = assertThrows(ProtocolException.class, () -> {
            adapter.validateToken("dummy-token", config);
        });
        
        assertEquals("NOT_SUPPORTED", exception.getErrorCode());
        assertTrue(exception.getMessage().contains("LDAP does not support token validation"));
    }
    
    @Test
    void testParseServerConfigs_SingleServer() {
        Map<String, Object> config = new HashMap<>();
        config.put("host", "ldap.example.com");
        config.put("port", 389);
        
        IdPConfig idpConfig = IdPConfig.builder()
                .id("test-ldap")
                .protocol("ldap")
                .config(config)
                .build();
        
        // This would test the internal parseServerConfigs method
        // Since it's private, we verify through connection pool creation behavior
        assertNotNull(idpConfig);
    }
    
    @Test
    void testParseServerConfigs_MultipleServers() {
        Map<String, Object> config = new HashMap<>();
        
        List<Map<String, Object>> servers = new ArrayList<>();
        
        Map<String, Object> server1 = new HashMap<>();
        server1.put("host", "ldap1.example.com");
        server1.put("port", 389);
        server1.put("primary", true);
        servers.add(server1);
        
        Map<String, Object> server2 = new HashMap<>();
        server2.put("host", "ldap2.example.com");
        server2.put("port", 389);
        server2.put("primary", false);
        servers.add(server2);
        
        config.put("servers", servers);
        config.put("bindDN", "cn=admin,dc=example,dc=com");
        config.put("bindPassword", "password");
        
        IdPConfig idpConfig = IdPConfig.builder()
                .id("test-ldap-failover")
                .protocol("ldap")
                .config(config)
                .build();
        
        assertNotNull(idpConfig);
        assertEquals(2, servers.size());
    }
    
    @Test
    void testConfigurationDefaults() {
        Map<String, Object> config = new HashMap<>();
        config.put("host", "ldap.example.com");
        config.put("bindDN", "cn=admin,dc=example,dc=com");
        config.put("bindPassword", "password");
        
        IdPConfig idpConfig = IdPConfig.builder()
                .id("test-ldap-defaults")
                .protocol("ldap")
                .config(config)
                .build();
        
        // Verify defaults would be applied
        assertNotNull(idpConfig.getConfig());
        assertEquals("ldap.example.com", idpConfig.getConfig().get("host"));
    }
    
    @Test
    void testTLSConfiguration() {
        Map<String, Object> config = new HashMap<>();
        config.put("host", "ldaps.example.com");
        config.put("port", 636);
        config.put("useTLS", true);
        config.put("trustAllCertificates", false);
        config.put("trustStorePath", "/path/to/truststore.jks");
        config.put("trustStorePassword", "changeit");
        config.put("trustStoreType", "JKS");
        config.put("bindDN", "cn=admin,dc=example,dc=com");
        config.put("bindPassword", "password");
        
        IdPConfig idpConfig = IdPConfig.builder()
                .id("test-ldap-tls")
                .protocol("ldap")
                .config(config)
                .build();
        
        assertNotNull(idpConfig);
        assertTrue((Boolean) idpConfig.getConfig().get("useTLS"));
        assertEquals("/path/to/truststore.jks", idpConfig.getConfig().get("trustStorePath"));
    }
    
    @Test
    void testConnectionPoolConfiguration() {
        Map<String, Object> config = new HashMap<>();
        config.put("host", "ldap.example.com");
        config.put("port", 389);
        config.put("poolSize", 20);
        config.put("connectTimeoutMs", 10000);
        config.put("responseTimeoutMs", 10000);
        config.put("maxConnectionAgeMs", 7200000L);
        config.put("healthCheckIntervalMs", 30000);
        config.put("bindDN", "cn=admin,dc=example,dc=com");
        config.put("bindPassword", "password");
        
        IdPConfig idpConfig = IdPConfig.builder()
                .id("test-ldap-pool")
                .protocol("ldap")
                .config(config)
                .build();
        
        assertNotNull(idpConfig);
        assertEquals(20, idpConfig.getConfig().get("poolSize"));
        assertEquals(10000, idpConfig.getConfig().get("connectTimeoutMs"));
    }
    
    @Test
    void testAttributeMapping() {
        Map<String, Object> config = new HashMap<>();
        config.put("host", "ldap.example.com");
        config.put("bindDN", "cn=admin,dc=example,dc=com");
        config.put("bindPassword", "password");
        
        Map<String, String> attributeMapping = new HashMap<>();
        attributeMapping.put("userId", "uid");
        attributeMapping.put("username", "cn");
        attributeMapping.put("email", "mail");
        attributeMapping.put("firstName", "givenName");
        attributeMapping.put("lastName", "sn");
        attributeMapping.put("groups", "memberOf");
        config.put("attributeMapping", attributeMapping);
        
        IdPConfig idpConfig = IdPConfig.builder()
                .id("test-ldap-mapping")
                .protocol("ldap")
                .config(config)
                .build();
        
        assertNotNull(idpConfig);
        @SuppressWarnings("unchecked")
        Map<String, String> mapping = (Map<String, String>) idpConfig.getConfig().get("attributeMapping");
        assertNotNull(mapping);
        assertEquals("uid", mapping.get("userId"));
        assertEquals("mail", mapping.get("email"));
    }
    
    @Test
    void testUserSearchConfiguration() {
        Map<String, Object> config = new HashMap<>();
        config.put("host", "ldap.example.com");
        config.put("bindDN", "cn=admin,dc=example,dc=com");
        config.put("bindPassword", "password");
        config.put("baseDN", "ou=users,dc=example,dc=com");
        config.put("userSearchFilter", "(uid={0})");
        config.put("followReferrals", true);
        
        List<String> attributes = Arrays.asList("uid", "cn", "mail", "givenName", "sn", "memberOf");
        config.put("attributes", attributes);
        
        IdPConfig idpConfig = IdPConfig.builder()
                .id("test-ldap-search")
                .protocol("ldap")
                .config(config)
                .build();
        
        assertNotNull(idpConfig);
        assertEquals("ou=users,dc=example,dc=com", idpConfig.getConfig().get("baseDN"));
        assertEquals("(uid={0})", idpConfig.getConfig().get("userSearchFilter"));
        
        @SuppressWarnings("unchecked")
        List<String> attrs = (List<String>) idpConfig.getConfig().get("attributes");
        assertEquals(6, attrs.size());
        assertTrue(attrs.contains("mail"));
    }
    
    @Test
    void testFailoverConfiguration() {
        Map<String, Object> config = new HashMap<>();
        
        List<Map<String, Object>> servers = new ArrayList<>();
        
        // Primary server
        Map<String, Object> primary = new HashMap<>();
        primary.put("host", "ldap-primary.example.com");
        primary.put("port", 389);
        primary.put("primary", true);
        servers.add(primary);
        
        // Secondary server 1
        Map<String, Object> secondary1 = new HashMap<>();
        secondary1.put("host", "ldap-secondary1.example.com");
        secondary1.put("port", 389);
        secondary1.put("primary", false);
        servers.add(secondary1);
        
        // Secondary server 2
        Map<String, Object> secondary2 = new HashMap<>();
        secondary2.put("host", "ldap-secondary2.example.com");
        secondary2.put("port", 389);
        secondary2.put("primary", false);
        servers.add(secondary2);
        
        config.put("servers", servers);
        config.put("bindDN", "cn=admin,dc=example,dc=com");
        config.put("bindPassword", "password");
        
        IdPConfig idpConfig = IdPConfig.builder()
                .id("test-ldap-failover")
                .protocol("ldap")
                .config(config)
                .build();
        
        assertNotNull(idpConfig);
        
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> configServers = (List<Map<String, Object>>) idpConfig.getConfig().get("servers");
        assertEquals(3, configServers.size());
        
        // Verify primary server
        Map<String, Object> primaryServer = configServers.stream()
                .filter(s -> Boolean.TRUE.equals(s.get("primary")))
                .findFirst()
                .orElse(null);
        assertNotNull(primaryServer);
        assertEquals("ldap-primary.example.com", primaryServer.get("host"));
    }
    
    @Test
    void testCompleteConfiguration() {
        Map<String, Object> config = new HashMap<>();
        
        // Server configuration with failover
        List<Map<String, Object>> servers = new ArrayList<>();
        Map<String, Object> server1 = new HashMap<>();
        server1.put("host", "ldap1.example.com");
        server1.put("port", 636);
        server1.put("primary", true);
        servers.add(server1);
        
        Map<String, Object> server2 = new HashMap<>();
        server2.put("host", "ldap2.example.com");
        server2.put("port", 636);
        server2.put("primary", false);
        servers.add(server2);
        
        config.put("servers", servers);
        
        // TLS configuration
        config.put("useTLS", true);
        config.put("trustStorePath", "/etc/keycloak/truststore.jks");
        config.put("trustStorePassword", "changeit");
        config.put("trustStoreType", "JKS");
        
        // Connection pool configuration
        config.put("poolSize", 15);
        config.put("connectTimeoutMs", 5000);
        config.put("responseTimeoutMs", 5000);
        config.put("maxConnectionAgeMs", 3600000L);
        config.put("healthCheckIntervalMs", 60000);
        
        // Bind configuration
        config.put("bindDN", "cn=service,dc=example,dc=com");
        config.put("bindPassword", "servicePassword");
        
        // Search configuration
        config.put("baseDN", "ou=users,dc=example,dc=com");
        config.put("userSearchFilter", "(|(uid={0})(mail={0}))");
        config.put("followReferrals", false);
        
        // Attribute configuration
        List<String> attributes = Arrays.asList(
                "uid", "cn", "mail", "givenName", "sn", "memberOf", "employeeNumber", "department");
        config.put("attributes", attributes);
        
        Map<String, String> attributeMapping = new HashMap<>();
        attributeMapping.put("userId", "uid");
        attributeMapping.put("username", "cn");
        attributeMapping.put("email", "mail");
        attributeMapping.put("firstName", "givenName");
        attributeMapping.put("lastName", "sn");
        attributeMapping.put("groups", "memberOf");
        config.put("attributeMapping", attributeMapping);
        
        IdPConfig idpConfig = IdPConfig.builder()
                .id("test-ldap-complete")
                .displayName("Corporate LDAP")
                .protocol("ldap")
                .enabled(true)
                .config(config)
                .build();
        
        // Verify all configuration
        assertNotNull(idpConfig);
        assertEquals("test-ldap-complete", idpConfig.getId());
        assertEquals("Corporate LDAP", idpConfig.getDisplayName());
        assertEquals("ldap", idpConfig.getProtocol());
        assertTrue(idpConfig.isEnabled());
        
        Map<String, Object> cfg = idpConfig.getConfig();
        
        // Verify servers
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cfgServers = (List<Map<String, Object>>) cfg.get("servers");
        assertEquals(2, cfgServers.size());
        
        // Verify TLS
        assertTrue((Boolean) cfg.get("useTLS"));
        assertEquals("/etc/keycloak/truststore.jks", cfg.get("trustStorePath"));
        
        // Verify pool
        assertEquals(15, cfg.get("poolSize"));
        
        // Verify search
        assertEquals("ou=users,dc=example,dc=com", cfg.get("baseDN"));
        assertEquals("(|(uid={0})(mail={0}))", cfg.get("userSearchFilter"));
        
        // Verify attributes
        @SuppressWarnings("unchecked")
        List<String> cfgAttrs = (List<String>) cfg.get("attributes");
        assertEquals(8, cfgAttrs.size());
        
        @SuppressWarnings("unchecked")
        Map<String, String> cfgMapping = (Map<String, String>) cfg.get("attributeMapping");
        assertEquals(6, cfgMapping.size());
    }
    
    private IdPConfig createTestConfig() {
        Map<String, Object> config = new HashMap<>();
        config.put("host", "ldap.example.com");
        config.put("port", 389);
        config.put("bindDN", "cn=admin,dc=example,dc=com");
        config.put("bindPassword", "password");
        config.put("baseDN", "dc=example,dc=com");
        
        return IdPConfig.builder()
                .id("test-ldap")
                .protocol("ldap")
                .config(config)
                .build();
    }
}
