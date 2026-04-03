# Design Document

## Overview

The Multi-IdP Federation Hub is a Keycloak extension that transforms Keycloak into an enterprise-grade IAM gateway capable of intelligently routing authentication requests across multiple heterogeneous Identity Providers. The system operates as a middleware layer within Keycloak, leveraging Keycloak's SPI (Service Provider Interface) architecture to intercept authentication flows, apply policy-based routing decisions, enrich tokens with external data, and provide comprehensive audit capabilities.

### Key Design Principles

1. **Non-invasive Extension**: Built as Keycloak SPI implementations, not core modifications
2. **Zero-downtime Operations**: All configuration changes via API without restart requirements
3. **Fail-safe Defaults**: Graceful degradation when external dependencies fail
4. **Protocol Agnostic**: Unified interface regardless of underlying IdP protocol (OIDC/SAML/LDAP)
5. **Observable**: Comprehensive metrics, logging, and event streaming for operations

### High-Level Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                     Client Applications                      │
│            (Web, Mobile, Partner APIs, B2B)                  │
└────────────────────────┬────────────────────────────────────┘
                         │ OIDC/SAML
                         ▼
┌─────────────────────────────────────────────────────────────┐
│                  Keycloak + Federation Hub                   │
│ ┌─────────────────────────────────────────────────────────┐ │
│ │              Authentication Flow Interceptor             │ │
│ └──────────────────────────┬──────────────────────────────┘ │
│                            ▼                                 │
│ ┌─────────────────────────────────────────────────────────┐ │
│ │                   Federation Router                      │ │
│ │  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐  │ │
│ │  │Context Parser│  │Policy Engine │  │Rule Evaluator│  │ │
│ │  └──────────────┘  └──────────────┘  └──────────────┘  │ │
│ └──────────────────────────┬──────────────────────────────┘ │
│                            ▼                                 │
│ ┌─────────────────────────────────────────────────────────┐ │
│ │              Dynamic IdP Registry & Cache                │ │
│ │         (Redis/Infinispan + Metadata Store)              │ │
│ └──────────────────────────┬──────────────────────────────┘ │
│                            ▼                                 │
│ ┌─────────────────────────────────────────────────────────┐ │
│ │                 Protocol Adapters                        │ │
│ │    [OIDC Adapter] [SAML Adapter] [LDAP Adapter]         │ │
│ └──────────────────────────┬──────────────────────────────┘ │
│                            ▼                                 │
│ ┌─────────────────────────────────────────────────────────┐ │
│ │              Token Mapper & Claim Enricher               │ │
│ └──────────────────────────┬──────────────────────────────┘ │
│                            ▼                                 │
│ ┌─────────────────────────────────────────────────────────┐ │
│ │         Audit Streamer & Circuit Breaker                 │ │
│ └─────────────────────────────────────────────────────────┘ │
└────────────────────────┬────────────────────────────────────┘
                         ▼
┌─────────────────────────────────────────────────────────────┐
│                    External IdP Ecosystem                    │
│  [Azure AD] [Google] [Auth0] [SAML Partners] [LDAP/AD]     │
└─────────────────────────────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────────┐
│              Observability & Integration Layer               │
│        [Kafka] [Prometheus] [ELK] [External APIs]           │
└─────────────────────────────────────────────────────────────┘
```

## Architecture

### Component Architecture


#### 1. Authentication Flow Interceptor

**Purpose**: Entry point that intercepts Keycloak authentication flows before IdP selection.

**Implementation**: 
- Extends `AuthenticationFlowContext` via custom `Authenticator` SPI
- Hooks into `IDENTITY_PROVIDER_REDIRECTOR` authentication execution
- Captures user context: email (from login hint), client ID, HTTP headers, IP address

**Key Responsibilities**:
- Extract authentication context from request
- Delegate to Federation Router for IdP selection
- Handle authentication flow continuation or redirection

**SPI Used**: `org.keycloak.authentication.AuthenticatorFactory`

#### 2. Federation Router

**Purpose**: Core decision engine that determines which IdP to use based on policies.

**Components**:

**a) Context Parser**
- Extracts structured context from raw HTTP request
- Normalizes email domains (lowercase, trim)
- Parses custom headers (X-Partner, X-Tenant, etc.)
- Builds `AuthenticationContext` object

**b) Policy Engine**
- Loads routing rules from Metadata Store
- Evaluates rules in priority order (highest first)
- Supports rule DSL with conditions:
  - `email_domain`: Domain-based routing
  - `client_id`: Application-specific routing
  - `header`: Custom header matching
  - `ip_range`: IP-based routing (CIDR notation)
  - `time_window`: Time-based routing (business hours)

**c) Rule Evaluator**
- Implements rule matching logic
- Supports logical operators (AND, OR, NOT)
- Returns matched IdP identifier or default

**Data Structures**:
```java
class AuthenticationContext {
    String emailDomain;
    String clientId;
    Map<String, String> headers;
    String ipAddress;
    LocalDateTime timestamp;
}

class RoutingRule {
    String id;
    int priority;
    List<Condition> conditions;
    String targetIdpId;
    boolean enabled;
}

class Condition {
    String field; // email_domain, client_id, header, etc.
    String operator; // equals, contains, matches, in_range
    String value;
}
```

**SPI Used**: Custom SPI `FederationRouterProvider`


#### 3. Dynamic IdP Registry

**Purpose**: Manages IdP configurations with runtime registration/deregistration capabilities.

**Architecture**:
- **API Layer**: REST endpoints for CRUD operations on IdP configs
- **Validation Layer**: Schema validation for OIDC/SAML/LDAP configs
- **Persistence Layer**: Stores configs in Keycloak database + cache
- **Notification Layer**: Broadcasts config changes to all cluster nodes

**Storage Strategy**:
- Primary: Keycloak JPA entities (custom tables)
- Cache: Redis/Infinispan for fast lookup
- Cache invalidation: Pub/sub pattern for cluster sync

**API Endpoints**:
```
POST   /realms/{realm}/federation-hub/idps
GET    /realms/{realm}/federation-hub/idps
GET    /realms/{realm}/federation-hub/idps/{idpId}
PUT    /realms/{realm}/federation-hub/idps/{idpId}
DELETE /realms/{realm}/federation-hub/idps/{idpId}
POST   /realms/{realm}/federation-hub/idps/{idpId}/test
```

**Configuration Schema**:
```json
{
  "id": "azure-ad-corp",
  "displayName": "Corporate Azure AD",
  "protocol": "oidc",
  "enabled": true,
  "config": {
    "authorizationUrl": "https://login.microsoftonline.com/{tenant}/oauth2/v2.0/authorize",
    "tokenUrl": "https://login.microsoftonline.com/{tenant}/oauth2/v2.0/token",
    "clientId": "...",
    "clientSecret": "...",
    "defaultScopes": "openid profile email"
  },
  "mappers": [
    {
      "name": "email",
      "type": "attribute-importer",
      "config": {
        "claim": "email",
        "userAttribute": "email"
      }
    }
  ]
}
```

**SPI Used**: 
- Custom REST resource via `RealmResourceProviderFactory`
- `IdentityProviderFactory` for protocol adapters

#### 4. Metadata Store & Cache Layer

**Purpose**: High-performance storage for IdP metadata, routing rules, and session data.

**Cache Strategy**:

**Tier 1 - Local Cache (Caffeine)**:
- Size: 1000 entries
- TTL: 60 seconds
- Use: Hot IdP metadata, active routing rules

**Tier 2 - Distributed Cache (Redis/Infinispan)**:
- TTL: Configurable (300-86400 seconds)
- Use: IdP metadata, OIDC discovery documents, SAML metadata
- Eviction: LRU policy

**Tier 3 - Database (Keycloak JPA)**:
- Persistent storage for all configurations
- Source of truth for cache refresh

**Cache Keys**:
```
idp:metadata:{idpId}           -> IdP configuration
idp:discovery:{idpId}          -> OIDC discovery document
idp:saml-metadata:{idpId}      -> SAML metadata XML
routing:rules:{realm}          -> List of routing rules
circuit:state:{idpId}          -> Circuit breaker state
```

**Refresh Strategy**:
- Background refresh 30 seconds before expiry
- On-demand refresh on cache miss
- Stale-while-revalidate pattern for resilience

**SPI Used**: 
- `InfinispanConnectionProvider` for Infinispan
- Custom `CacheProvider` SPI for Redis integration


#### 5. Protocol Adapters

**Purpose**: Normalize authentication flows across different IdP protocols.

**OIDC Adapter**:
- Implements OAuth 2.0 / OIDC flows (authorization code, implicit, hybrid)
- Handles OIDC discovery document parsing
- Token validation (signature, expiry, issuer)
- Userinfo endpoint integration
- PKCE support for mobile clients

**SAML Adapter**:
- SAML 2.0 Web SSO profile
- Metadata parsing and validation
- Assertion validation (signature, conditions, audience)
- Attribute extraction from assertions
- Support for encrypted assertions

**LDAP Adapter**:
- LDAP bind authentication
- User search and attribute retrieval
- Connection pooling
- Failover to secondary LDAP servers
- TLS/SSL support

**Unified Interface**:
```java
interface ProtocolAdapter {
    AuthenticationResult authenticate(AuthenticationContext context, IdPConfig idpConfig);
    UserProfile getUserProfile(String accessToken, IdPConfig idpConfig);
    void validateToken(String token, IdPConfig idpConfig);
}

class AuthenticationResult {
    boolean success;
    String userId;
    Map<String, Object> attributes;
    String accessToken;
    String idToken;
    String refreshToken;
}
```

**SPI Used**: 
- `IdentityProvider` SPI for protocol implementations
- Custom `ProtocolAdapterFactory` SPI

#### 6. Token Mapper & Claim Enricher

**Purpose**: Transform IdP attributes to Keycloak user model and enrich with external data.

**Token Mapper**:
- Maps IdP-specific attributes to standard Keycloak attributes
- Supports expression language for complex mappings
- Handles nested JSON structures
- Type conversion (string, number, boolean, array)

**Mapping Configuration**:
```json
{
  "mappings": [
    {
      "source": "$.email",
      "target": "email",
      "type": "string"
    },
    {
      "source": "$.groups[*]",
      "target": "groups",
      "type": "array"
    },
    {
      "source": "$.profile.department",
      "target": "department",
      "type": "string",
      "defaultValue": "Unknown"
    }
  ]
}
```

**Claim Enricher**:
- Invokes external REST APIs to fetch additional user data
- Async execution with timeout (3 seconds default)
- Retry logic with exponential backoff
- Circuit breaker per external API
- Response caching (per-session)

**Enrichment Flow**:
1. User authenticates via IdP
2. Basic attributes mapped to user model
3. Enricher identifies configured enrichment APIs
4. Parallel API calls with timeout
5. Merge responses into token claims
6. Continue token issuance

**Configuration**:
```json
{
  "enrichers": [
    {
      "name": "customer-segment",
      "url": "https://api.internal/users/{userId}/segment",
      "method": "GET",
      "timeout": 2000,
      "headers": {
        "Authorization": "Bearer ${api.token}"
      },
      "mapping": {
        "$.segment": "customerSegment",
        "$.tier": "customerTier"
      },
      "optional": true
    }
  ]
}
```

**SPI Used**: 
- `ProtocolMapper` SPI for token mapping
- Custom `ClaimEnricherProvider` SPI


#### 7. Circuit Breaker & Resilience

**Purpose**: Protect system from cascading failures when IdPs are unavailable.

**Circuit Breaker States**:
- **CLOSED**: Normal operation, requests pass through
- **OPEN**: IdP marked as failed, requests rejected immediately
- **HALF_OPEN**: Testing if IdP recovered, limited requests allowed

**State Transitions**:
```
CLOSED --[failure threshold exceeded]--> OPEN
OPEN --[timeout elapsed]--> HALF_OPEN
HALF_OPEN --[test request succeeds]--> CLOSED
HALF_OPEN --[test request fails]--> OPEN
```

**Configuration**:
```java
class CircuitBreakerConfig {
    int failureThreshold = 5;        // Failures before opening
    int successThreshold = 2;        // Successes to close from half-open
    Duration timeout = Duration.ofSeconds(30);  // Time before retry
    Duration slowCallThreshold = Duration.ofSeconds(5);
}
```

**Failure Detection**:
- Connection timeout
- Read timeout
- HTTP 5xx errors
- SSL/TLS errors
- DNS resolution failures

**Fallback Strategies**:
1. Route to alternative IdP (if configured)
2. Return cached user profile (if available)
3. Fail authentication with user-friendly error
4. Emit alert to monitoring system

**Implementation**: 
- Resilience4j library integration
- Per-IdP circuit breaker instances
- Metrics exposed via Micrometer

**SPI Used**: Custom `ResilienceProvider` SPI

#### 8. Audit Streamer

**Purpose**: Comprehensive event logging and streaming for security monitoring.

**Event Types**:
- `FEDERATION_ROUTE_DECISION`: IdP selection made
- `FEDERATION_AUTH_SUCCESS`: User authenticated via IdP
- `FEDERATION_AUTH_FAILURE`: Authentication failed
- `FEDERATION_TOKEN_ENRICHED`: Claims enriched from external API
- `FEDERATION_IDP_REGISTERED`: New IdP added
- `FEDERATION_IDP_UPDATED`: IdP configuration changed
- `FEDERATION_IDP_DELETED`: IdP removed
- `FEDERATION_CIRCUIT_OPENED`: Circuit breaker opened for IdP
- `FEDERATION_CIRCUIT_CLOSED`: Circuit breaker closed for IdP

**Event Schema**:
```json
{
  "eventId": "uuid",
  "eventType": "FEDERATION_AUTH_SUCCESS",
  "timestamp": "2025-10-21T10:30:00Z",
  "realm": "master",
  "userId": "user-123",
  "clientId": "web-app",
  "idpId": "azure-ad-corp",
  "ipAddress": "192.168.1.100",
  "correlationId": "trace-xyz",
  "details": {
    "emailDomain": "company.com",
    "authDuration": 1234,
    "enrichmentApplied": true
  }
}
```

**Streaming Targets**:

**Kafka Integration**:
- Topic per event type or single topic with event type header
- Configurable serialization (JSON, Avro)
- At-least-once delivery guarantee
- Async send with buffering

**ELK Integration**:
- Direct HTTP shipping to Elasticsearch
- Logstash pipeline integration
- Index per day/week pattern

**SIEM Integration**:
- Syslog format support
- CEF (Common Event Format) support
- Custom webhook endpoints

**Configuration**:
```json
{
  "audit": {
    "enabled": true,
    "targets": [
      {
        "type": "kafka",
        "bootstrapServers": "kafka:9092",
        "topic": "keycloak-federation-events",
        "async": true
      },
      {
        "type": "elasticsearch",
        "url": "https://elk:9200",
        "index": "keycloak-federation"
      }
    ],
    "bufferSize": 1000,
    "flushInterval": 5000
  }
}
```

**SPI Used**: 
- `EventListenerProvider` SPI
- Custom `AuditStreamerProvider` SPI


## Components and Interfaces

### Core Interfaces

#### FederationRouterProvider

```java
public interface FederationRouterProvider extends Provider {
    /**
     * Select appropriate IdP based on authentication context
     */
    IdPSelectionResult selectIdP(AuthenticationContext context, RealmModel realm);
    
    /**
     * Evaluate routing rules without executing
     */
    IdPSelectionResult evaluateRules(AuthenticationContext context, List<RoutingRule> rules);
    
    /**
     * Get default IdP for realm
     */
    String getDefaultIdP(RealmModel realm);
}

public class IdPSelectionResult {
    private String idpId;
    private String reason;
    private RoutingRule matchedRule;
    private boolean isDefault;
}
```

#### DynamicIdPRegistry

```java
public interface DynamicIdPRegistry extends Provider {
    /**
     * Register new IdP configuration
     */
    IdPConfig registerIdP(RealmModel realm, IdPConfigRequest request) throws ValidationException;
    
    /**
     * Update existing IdP configuration
     */
    IdPConfig updateIdP(RealmModel realm, String idpId, IdPConfigRequest request) throws ValidationException;
    
    /**
     * Remove IdP configuration
     */
    void deleteIdP(RealmModel realm, String idpId);
    
    /**
     * Get IdP configuration by ID
     */
    Optional<IdPConfig> getIdP(RealmModel realm, String idpId);
    
    /**
     * List all IdPs for realm
     */
    List<IdPConfig> listIdPs(RealmModel realm);
    
    /**
     * Test IdP connectivity
     */
    IdPTestResult testIdP(RealmModel realm, String idpId);
}
```

#### ClaimEnricherProvider

```java
public interface ClaimEnricherProvider extends Provider {
    /**
     * Enrich user attributes with external data
     */
    CompletableFuture<Map<String, Object>> enrichClaims(
        UserModel user, 
        Map<String, Object> existingClaims,
        List<EnrichmentConfig> enrichers
    );
    
    /**
     * Enrich synchronously with timeout
     */
    Map<String, Object> enrichClaimsSync(
        UserModel user,
        Map<String, Object> existingClaims,
        List<EnrichmentConfig> enrichers,
        Duration timeout
    );
}
```

#### AuditStreamerProvider

```java
public interface AuditStreamerProvider extends Provider {
    /**
     * Stream federation event to configured targets
     */
    void streamEvent(FederationEvent event);
    
    /**
     * Stream event asynchronously
     */
    CompletableFuture<Void> streamEventAsync(FederationEvent event);
    
    /**
     * Flush buffered events
     */
    void flush();
}
```

### REST API Specification

#### IdP Management API

```
POST /realms/{realm}/federation-hub/idps
Content-Type: application/json

{
  "id": "azure-ad-corp",
  "displayName": "Corporate Azure AD",
  "protocol": "oidc",
  "enabled": true,
  "config": { ... },
  "mappers": [ ... ]
}

Response: 201 Created
{
  "id": "azure-ad-corp",
  "displayName": "Corporate Azure AD",
  "protocol": "oidc",
  "enabled": true,
  "createdAt": "2025-10-21T10:00:00Z",
  "updatedAt": "2025-10-21T10:00:00Z"
}
```

#### Routing Rules API

```
POST /realms/{realm}/federation-hub/rules
Content-Type: application/json

{
  "id": "route-corp-users",
  "priority": 100,
  "enabled": true,
  "conditions": [
    {
      "field": "email_domain",
      "operator": "equals",
      "value": "company.com"
    }
  ],
  "targetIdpId": "azure-ad-corp"
}

Response: 201 Created
```

```
GET /realms/{realm}/federation-hub/rules

Response: 200 OK
[
  {
    "id": "route-corp-users",
    "priority": 100,
    "enabled": true,
    "conditions": [ ... ],
    "targetIdpId": "azure-ad-corp"
  }
]
```

#### Rule Testing API

```
POST /realms/{realm}/federation-hub/rules/test
Content-Type: application/json

{
  "emailDomain": "company.com",
  "clientId": "web-app",
  "headers": {
    "X-Partner": "acme"
  }
}

Response: 200 OK
{
  "selectedIdpId": "azure-ad-corp",
  "matchedRule": {
    "id": "route-corp-users",
    "priority": 100
  },
  "reason": "Matched email domain condition"
}
```

#### Metrics API

```
GET /realms/{realm}/federation-hub/metrics

Response: 200 OK
{
  "authenticationsByIdp": {
    "azure-ad-corp": 1234,
    "google-workspace": 567
  },
  "routingDecisionLatencyMs": {
    "p50": 12,
    "p95": 45,
    "p99": 120
  },
  "cacheHitRatio": 0.87,
  "circuitBreakerStates": {
    "azure-ad-corp": "CLOSED",
    "google-workspace": "CLOSED"
  }
}
```


## Data Models

### Database Schema

#### IdP Configuration Table

```sql
CREATE TABLE federation_idp_config (
    id VARCHAR(255) PRIMARY KEY,
    realm_id VARCHAR(255) NOT NULL,
    display_name VARCHAR(255) NOT NULL,
    protocol VARCHAR(50) NOT NULL, -- oidc, saml, ldap
    enabled BOOLEAN DEFAULT true,
    config_json TEXT NOT NULL,
    mappers_json TEXT,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    FOREIGN KEY (realm_id) REFERENCES realm(id) ON DELETE CASCADE,
    INDEX idx_realm_enabled (realm_id, enabled)
);
```

#### Routing Rules Table

```sql
CREATE TABLE federation_routing_rule (
    id VARCHAR(255) PRIMARY KEY,
    realm_id VARCHAR(255) NOT NULL,
    priority INT NOT NULL,
    enabled BOOLEAN DEFAULT true,
    conditions_json TEXT NOT NULL,
    target_idp_id VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    FOREIGN KEY (realm_id) REFERENCES realm(id) ON DELETE CASCADE,
    FOREIGN KEY (target_idp_id) REFERENCES federation_idp_config(id) ON DELETE CASCADE,
    INDEX idx_realm_priority (realm_id, priority DESC)
);
```

#### Enrichment Configuration Table

```sql
CREATE TABLE federation_enrichment_config (
    id VARCHAR(255) PRIMARY KEY,
    realm_id VARCHAR(255) NOT NULL,
    name VARCHAR(255) NOT NULL,
    url VARCHAR(1024) NOT NULL,
    method VARCHAR(10) NOT NULL,
    timeout_ms INT DEFAULT 3000,
    headers_json TEXT,
    mapping_json TEXT NOT NULL,
    optional BOOLEAN DEFAULT true,
    enabled BOOLEAN DEFAULT true,
    FOREIGN KEY (realm_id) REFERENCES realm(id) ON DELETE CASCADE
);
```

#### Audit Event Table (Optional - for local storage)

```sql
CREATE TABLE federation_audit_event (
    id VARCHAR(255) PRIMARY KEY,
    event_type VARCHAR(100) NOT NULL,
    realm_id VARCHAR(255) NOT NULL,
    user_id VARCHAR(255),
    client_id VARCHAR(255),
    idp_id VARCHAR(255),
    ip_address VARCHAR(45),
    correlation_id VARCHAR(255),
    details_json TEXT,
    timestamp TIMESTAMP NOT NULL,
    INDEX idx_realm_timestamp (realm_id, timestamp DESC),
    INDEX idx_event_type (event_type),
    INDEX idx_correlation (correlation_id)
);
```

### JPA Entities

```java
@Entity
@Table(name = "federation_idp_config")
public class FederationIdPConfigEntity {
    @Id
    private String id;
    
    @Column(name = "realm_id")
    private String realmId;
    
    @Column(name = "display_name")
    private String displayName;
    
    @Column(name = "protocol")
    @Enumerated(EnumType.STRING)
    private IdPProtocol protocol;
    
    @Column(name = "enabled")
    private boolean enabled;
    
    @Column(name = "config_json", columnDefinition = "TEXT")
    @Convert(converter = JsonConverter.class)
    private Map<String, Object> config;
    
    @Column(name = "mappers_json", columnDefinition = "TEXT")
    @Convert(converter = JsonConverter.class)
    private List<MapperConfig> mappers;
    
    @Column(name = "created_at")
    private Instant createdAt;
    
    @Column(name = "updated_at")
    private Instant updatedAt;
}
```

### Configuration Models

#### Rule DSL Schema

```yaml
# Example routing rules configuration
rules:
  - id: route-corporate-users
    priority: 100
    enabled: true
    conditions:
      - field: email_domain
        operator: equals
        value: company.com
    action:
      targetIdpId: azure-ad-corp
      
  - id: route-partner-users
    priority: 90
    enabled: true
    conditions:
      - field: header
        operator: equals
        key: X-Partner
        value: acme-corp
      - field: client_id
        operator: in
        value: [partner-portal, partner-api]
    action:
      targetIdpId: partner-saml
      
  - id: route-google-users
    priority: 80
    enabled: true
    conditions:
      - field: email_domain
        operator: in
        value: [gmail.com, googlemail.com]
    action:
      targetIdpId: google-oauth
      
  - id: business-hours-ldap
    priority: 70
    enabled: true
    conditions:
      - field: time_window
        operator: between
        value: 
          start: "08:00"
          end: "18:00"
          timezone: "Asia/Ho_Chi_Minh"
      - field: email_domain
        operator: equals
        value: internal.company.com
    action:
      targetIdpId: corporate-ldap
```


## Error Handling

### Error Categories and Strategies

#### 1. Configuration Errors

**Scenarios**:
- Invalid IdP configuration (malformed URLs, missing required fields)
- Invalid routing rule syntax
- Conflicting rule priorities

**Handling**:
- Validate on API submission, return 400 Bad Request with detailed error
- Schema validation using JSON Schema
- Dry-run validation before persisting
- Rollback on validation failure

**Error Response**:
```json
{
  "error": "INVALID_CONFIGURATION",
  "message": "IdP configuration validation failed",
  "details": [
    {
      "field": "config.tokenUrl",
      "error": "Invalid URL format"
    }
  ]
}
```

#### 2. Runtime Routing Errors

**Scenarios**:
- No matching rule found
- Target IdP not found
- Target IdP disabled

**Handling**:
- Fall back to default IdP
- Log warning with context
- Emit audit event
- Continue authentication flow

**Fallback Chain**:
```
1. Matched IdP from rules
2. Default IdP for realm
3. Keycloak built-in IdP selection
4. Fail with user-friendly error
```

#### 3. IdP Communication Errors

**Scenarios**:
- Connection timeout
- SSL/TLS errors
- HTTP 5xx errors
- Invalid response format

**Handling**:
- Circuit breaker activation
- Retry with exponential backoff (max 3 attempts)
- Fall back to alternative IdP if configured
- Cache last successful response (stale-while-revalidate)
- User-facing error: "Authentication service temporarily unavailable"

**Retry Configuration**:
```java
RetryConfig retryConfig = RetryConfig.custom()
    .maxAttempts(3)
    .waitDuration(Duration.ofMillis(500))
    .retryExceptions(IOException.class, TimeoutException.class)
    .ignoreExceptions(AuthenticationException.class)
    .build();
```

#### 4. Claim Enrichment Errors

**Scenarios**:
- External API timeout
- External API returns error
- Invalid response format

**Handling**:
- If enrichment is optional: log warning, continue without enrichment
- If enrichment is required: fail authentication with error
- Cache last successful enrichment (TTL: 5 minutes)
- Circuit breaker per external API

**Configuration**:
```json
{
  "enrichers": [
    {
      "name": "customer-data",
      "optional": true,
      "fallbackBehavior": "use-cached",
      "cacheTtl": 300
    }
  ]
}
```

#### 5. Cache Errors

**Scenarios**:
- Redis/Infinispan unavailable
- Cache corruption
- Serialization errors

**Handling**:
- Degrade to direct database queries
- Log error and alert operations
- Continue operation without cache
- Automatic cache rebuild on recovery

**Degradation Mode**:
```java
try {
    return cache.get(key);
} catch (CacheException e) {
    logger.warn("Cache unavailable, falling back to database", e);
    metrics.counter("cache.fallback").increment();
    return database.query(key);
}
```

#### 6. Audit Streaming Errors

**Scenarios**:
- Kafka unavailable
- Elasticsearch unreachable
- Buffer overflow

**Handling**:
- Buffer events in memory (max 1000 events)
- Persist overflow to local file
- Retry with exponential backoff
- Drop oldest events if buffer full
- Alert operations on sustained failure

**Buffer Management**:
```java
if (buffer.size() >= MAX_BUFFER_SIZE) {
    if (persistToFile) {
        fileBackup.write(buffer.poll());
    } else {
        buffer.poll(); // Drop oldest
        metrics.counter("audit.events.dropped").increment();
    }
}
```

### Error Monitoring

**Metrics to Track**:
- `federation.routing.errors` - Routing decision failures
- `federation.idp.errors` - IdP communication errors
- `federation.enrichment.errors` - Claim enrichment failures
- `federation.cache.errors` - Cache operation failures
- `federation.audit.errors` - Audit streaming failures

**Alerting Thresholds**:
- Error rate > 5% over 5 minutes
- Circuit breaker open for > 2 minutes
- Cache hit ratio < 50%
- Audit buffer > 80% full


## Testing Strategy

### Unit Testing

**Scope**: Individual components in isolation

**Key Test Areas**:

1. **Federation Router**
   - Rule matching logic with various conditions
   - Priority ordering
   - Default fallback behavior
   - Edge cases (empty rules, null values)

2. **Policy Engine**
   - DSL parsing and validation
   - Condition evaluation (equals, contains, in, matches)
   - Logical operators (AND, OR, NOT)
   - Time window calculations

3. **Token Mapper**
   - Attribute mapping from various IdP formats
   - JSONPath expression evaluation
   - Type conversions
   - Default value handling

4. **Claim Enricher**
   - API call mocking
   - Timeout handling
   - Response parsing and merging
   - Error scenarios

**Testing Framework**: JUnit 5, Mockito, AssertJ

**Example Test**:
```java
@Test
void shouldSelectIdPBasedOnEmailDomain() {
    // Given
    AuthenticationContext context = AuthenticationContext.builder()
        .emailDomain("company.com")
        .build();
    
    RoutingRule rule = RoutingRule.builder()
        .condition("email_domain", "equals", "company.com")
        .targetIdpId("azure-ad")
        .build();
    
    // When
    IdPSelectionResult result = router.selectIdP(context, List.of(rule));
    
    // Then
    assertThat(result.getIdpId()).isEqualTo("azure-ad");
    assertThat(result.getMatchedRule()).isEqualTo(rule);
}
```

### Integration Testing

**Scope**: Component interactions and external integrations

**Key Test Areas**:

1. **Database Integration**
   - JPA entity CRUD operations
   - Transaction management
   - Query performance
   - Schema migrations

2. **Cache Integration**
   - Redis/Infinispan connectivity
   - Cache invalidation
   - TTL behavior
   - Cluster synchronization

3. **REST API**
   - Endpoint functionality
   - Request validation
   - Response formats
   - Error handling

4. **IdP Protocol Adapters**
   - OIDC flow with mock IdP
   - SAML assertion parsing
   - LDAP bind authentication

**Testing Framework**: Testcontainers, WireMock, Keycloak Testcontainer

**Example Test**:
```java
@Testcontainers
@SpringBootTest
class DynamicIdPRegistryIntegrationTest {
    
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15");
    
    @Container
    static GenericContainer<?> redis = new GenericContainer<>("redis:7")
        .withExposedPorts(6379);
    
    @Test
    void shouldRegisterAndRetrieveIdP() {
        // Given
        IdPConfigRequest request = IdPConfigRequest.builder()
            .id("test-idp")
            .protocol("oidc")
            .config(Map.of("authorizationUrl", "https://idp.example.com/auth"))
            .build();
        
        // When
        IdPConfig created = registry.registerIdP(realm, request);
        IdPConfig retrieved = registry.getIdP(realm, "test-idp").orElseThrow();
        
        // Then
        assertThat(retrieved).isEqualTo(created);
    }
}
```

### End-to-End Testing

**Scope**: Complete authentication flows through Keycloak

**Test Scenarios**:

1. **Basic Federation Flow**
   - User initiates login
   - Router selects IdP based on email
   - User authenticates at IdP
   - Token issued by Keycloak

2. **Multi-IdP Scenario**
   - Different users routed to different IdPs
   - Verify correct IdP selection
   - Verify token claims

3. **Claim Enrichment Flow**
   - User authenticates
   - External API called for enrichment
   - Enriched claims in token

4. **Failure Scenarios**
   - IdP unavailable (circuit breaker)
   - Enrichment API timeout
   - Cache unavailable

**Testing Framework**: Selenium/Playwright, Keycloak Admin Client

**Example Test**:
```java
@Test
void shouldAuthenticateUserThroughCorrectIdP() {
    // Given
    String email = "user@company.com";
    
    // When
    browser.navigateTo(appUrl);
    browser.enterEmail(email);
    browser.clickLogin();
    
    // Then
    assertThat(browser.getCurrentUrl()).contains("azure-ad");
    
    // Complete authentication
    browser.enterPassword("password");
    browser.submit();
    
    // Verify token
    String token = browser.getAccessToken();
    assertThat(jwtDecoder.decode(token).getClaim("email")).isEqualTo(email);
}
```

### Performance Testing

**Scope**: System behavior under load

**Test Scenarios**:

1. **Routing Performance**
   - Measure routing decision latency
   - Test with 100, 1000, 10000 rules
   - Target: < 50ms p99

2. **Cache Performance**
   - Cache hit ratio under load
   - Cache invalidation impact
   - Target: > 90% hit ratio

3. **Concurrent Authentication**
   - 1000 concurrent users
   - Multiple IdPs
   - Measure throughput and latency

4. **Enrichment Performance**
   - Parallel enrichment calls
   - Timeout behavior
   - Circuit breaker activation

**Testing Framework**: JMeter, Gatling

**Example Gatling Scenario**:
```scala
val scn = scenario("Federation Load Test")
  .exec(http("Initiate Login")
    .get("/auth/realms/test/protocol/openid-connect/auth")
    .queryParam("client_id", "test-client")
    .queryParam("login_hint", "user@company.com"))
  .pause(1)
  .exec(http("Complete Login")
    .post("/auth/realms/test/login-actions/authenticate"))

setUp(
  scn.inject(
    rampUsersPerSec(10) to 100 during (60 seconds),
    constantUsersPerSec(100) during (300 seconds)
  )
).protocols(httpProtocol)
```

### Security Testing

**Scope**: Security vulnerabilities and attack vectors

**Test Areas**:

1. **Input Validation**
   - SQL injection in API inputs
   - XSS in configuration values
   - SSRF in IdP URLs

2. **Authentication Bypass**
   - Token manipulation
   - Session fixation
   - CSRF attacks

3. **Authorization**
   - API endpoint access control
   - Realm isolation
   - Admin privilege escalation

4. **Cryptography**
   - Token signature validation
   - Certificate validation
   - Secure random generation

**Testing Framework**: OWASP ZAP, Burp Suite


## Deployment Architecture

### Packaging

**Artifact Structure**:
```
keycloak-federation-hub-{version}.jar
├── META-INF/
│   ├── services/
│   │   ├── org.keycloak.authentication.AuthenticatorFactory
│   │   ├── org.keycloak.events.EventListenerProviderFactory
│   │   ├── org.keycloak.services.resource.RealmResourceProviderFactory
│   │   └── [other SPI implementations]
│   └── keycloak-themes.json
├── com/keycloak/federation/
│   ├── router/
│   ├── registry/
│   ├── enricher/
│   ├── audit/
│   └── [other packages]
├── db/
│   └── migration/
│       ├── V1__create_federation_tables.sql
│       └── V2__add_enrichment_config.sql
└── config/
    └── default-config.yaml
```

**Installation**:
1. Copy JAR to `{keycloak-home}/providers/`
2. Run `kc.sh build` to register providers
3. Configure via environment variables or `keycloak.conf`
4. Restart Keycloak

### Configuration

**Environment Variables**:
```bash
# Cache Configuration
KC_FEDERATION_CACHE_TYPE=redis  # redis, infinispan, none
KC_FEDERATION_REDIS_HOST=localhost
KC_FEDERATION_REDIS_PORT=6379
KC_FEDERATION_CACHE_TTL=3600

# Circuit Breaker
KC_FEDERATION_CIRCUIT_FAILURE_THRESHOLD=5
KC_FEDERATION_CIRCUIT_TIMEOUT=30

# Audit Streaming
KC_FEDERATION_AUDIT_ENABLED=true
KC_FEDERATION_KAFKA_BOOTSTRAP_SERVERS=kafka:9092
KC_FEDERATION_KAFKA_TOPIC=keycloak-federation

# Enrichment
KC_FEDERATION_ENRICHMENT_TIMEOUT=3000
KC_FEDERATION_ENRICHMENT_RETRY_ATTEMPTS=2
```

**keycloak.conf**:
```properties
# Federation Hub Configuration
spi-federation-router-default-enabled=true
spi-federation-router-default-cache-enabled=true
spi-federation-router-default-cache-ttl=3600

spi-audit-streamer-kafka-enabled=true
spi-audit-streamer-kafka-bootstrap-servers=kafka:9092
spi-audit-streamer-kafka-topic=keycloak-federation
```

### High Availability Setup

**Architecture**:
```
                    ┌─────────────┐
                    │   Load      │
                    │   Balancer  │
                    └──────┬──────┘
                           │
        ┌──────────────────┼──────────────────┐
        │                  │                  │
   ┌────▼────┐       ┌────▼────┐       ┌────▼────┐
   │Keycloak │       │Keycloak │       │Keycloak │
   │ Node 1  │       │ Node 2  │       │ Node 3  │
   └────┬────┘       └────┬────┘       └────┬────┘
        │                  │                  │
        └──────────────────┼──────────────────┘
                           │
        ┌──────────────────┼──────────────────┐
        │                  │                  │
   ┌────▼────┐       ┌────▼────┐       ┌────▼────┐
   │PostgreSQL│      │  Redis  │       │  Kafka  │
   │ Cluster │       │ Cluster │       │ Cluster │
   └─────────┘       └─────────┘       └─────────┘
```

**Key Considerations**:

1. **Session Affinity**: Not required (stateless routing decisions)
2. **Cache Synchronization**: Redis pub/sub for config changes
3. **Database**: PostgreSQL with replication for HA
4. **Kafka**: Multi-broker setup for audit streaming
5. **Health Checks**: `/health/ready` and `/health/live` endpoints

### Monitoring and Observability

**Metrics (Prometheus)**:
```
# Routing Metrics
keycloak_federation_routing_decisions_total{idp="azure-ad",realm="master"}
keycloak_federation_routing_latency_seconds{quantile="0.95"}
keycloak_federation_routing_errors_total{reason="no_match"}

# IdP Metrics
keycloak_federation_idp_authentications_total{idp="azure-ad",status="success"}
keycloak_federation_idp_latency_seconds{idp="azure-ad",quantile="0.99"}
keycloak_federation_idp_errors_total{idp="azure-ad",error_type="timeout"}

# Circuit Breaker Metrics
keycloak_federation_circuit_state{idp="azure-ad",state="open"}
keycloak_federation_circuit_failures_total{idp="azure-ad"}

# Cache Metrics
keycloak_federation_cache_hits_total
keycloak_federation_cache_misses_total
keycloak_federation_cache_evictions_total

# Enrichment Metrics
keycloak_federation_enrichment_calls_total{enricher="customer-data",status="success"}
keycloak_federation_enrichment_latency_seconds{enricher="customer-data"}

# Audit Metrics
keycloak_federation_audit_events_total{event_type="auth_success"}
keycloak_federation_audit_buffer_size
keycloak_federation_audit_dropped_events_total
```

**Logging**:
```
# Log Format (JSON)
{
  "timestamp": "2025-10-21T10:30:00.123Z",
  "level": "INFO",
  "logger": "com.keycloak.federation.router.FederationRouter",
  "message": "IdP selected for user",
  "context": {
    "realm": "master",
    "userId": "user-123",
    "emailDomain": "company.com",
    "selectedIdp": "azure-ad",
    "matchedRule": "route-corp-users",
    "latencyMs": 12,
    "correlationId": "trace-xyz"
  }
}
```

**Distributed Tracing**:
- OpenTelemetry integration
- Trace context propagation through authentication flow
- Spans for: routing decision, IdP communication, enrichment calls
- Export to Jaeger/Zipkin

**Dashboards**:

1. **Operations Dashboard**
   - Authentication rate by IdP
   - Error rate and types
   - Circuit breaker states
   - Cache performance

2. **Business Dashboard**
   - User distribution by IdP
   - Authentication success rate
   - Peak usage times
   - Partner activity

3. **Performance Dashboard**
   - Latency percentiles (p50, p95, p99)
   - Throughput
   - Resource utilization
   - Database query performance

### Security Considerations

**Secrets Management**:
- IdP client secrets stored encrypted in database
- Use Keycloak Vault SPI for external secret stores (HashiCorp Vault, AWS Secrets Manager)
- Rotate secrets via API without downtime

**Network Security**:
- TLS for all IdP communications
- Certificate pinning for critical IdPs
- Mutual TLS for B2B partner connections
- IP allowlisting for admin APIs

**Audit and Compliance**:
- All configuration changes logged with admin identity
- Authentication events streamed to SIEM
- Retention policy for audit logs
- GDPR compliance for user data

**Input Validation**:
- Strict schema validation for API inputs
- URL validation to prevent SSRF
- SQL injection prevention via parameterized queries
- XSS prevention in configuration values


## Implementation Phases

### Phase 1: Core Foundation (Weeks 1-3)

**Objectives**:
- Establish project structure and build system
- Implement basic SPI framework
- Create database schema and JPA entities
- Basic REST API for IdP management

**Deliverables**:
- Maven/Gradle project with Keycloak dependencies
- Database migration scripts
- JPA entities for IdP config and routing rules
- REST endpoints for CRUD operations on IdPs
- Basic unit tests

**Success Criteria**:
- Can register IdP via API
- Configuration persisted to database
- Basic validation working

### Phase 2: Routing Engine (Weeks 4-6)

**Objectives**:
- Implement Federation Router with rule evaluation
- Policy Engine with DSL support
- Authentication flow interceptor
- Integration with Keycloak authentication flow

**Deliverables**:
- FederationRouterProvider implementation
- Rule DSL parser and evaluator
- Custom Authenticator for flow interception
- Routing decision logic with priority handling
- Unit and integration tests

**Success Criteria**:
- User routed to correct IdP based on email domain
- Rules evaluated in priority order
- Default fallback working
- Routing latency < 50ms p99

### Phase 3: Protocol Adapters (Weeks 7-9)

**Objectives**:
- Implement OIDC adapter
- Implement SAML adapter
- Implement LDAP adapter
- Token mapping and attribute extraction

**Deliverables**:
- OIDC protocol adapter with discovery support
- SAML protocol adapter with metadata parsing
- LDAP adapter with connection pooling
- Token mapper for attribute transformation
- Protocol-specific tests

**Success Criteria**:
- Can authenticate via OIDC IdP
- Can authenticate via SAML IdP
- Can authenticate via LDAP
- Attributes correctly mapped to Keycloak user model

### Phase 4: Caching & Performance (Weeks 10-11)

**Objectives**:
- Implement cache layer with Redis/Infinispan
- Metadata caching and refresh
- Performance optimization
- Load testing

**Deliverables**:
- Cache provider implementation
- TTL and eviction policies
- Background refresh mechanism
- Performance test suite
- Optimization based on profiling

**Success Criteria**:
- Cache hit ratio > 90%
- Routing latency < 20ms p99 with cache
- System handles 1000 concurrent authentications
- Graceful degradation when cache unavailable

### Phase 5: Claim Enrichment (Weeks 12-13)

**Objectives**:
- Implement Claim Enricher
- External API integration
- Async execution with timeout
- Response caching

**Deliverables**:
- ClaimEnricherProvider implementation
- HTTP client with timeout and retry
- Response parsing and merging
- Configuration for enrichment APIs
- Tests with mock APIs

**Success Criteria**:
- Can enrich claims from external API
- Timeout handling working (3s default)
- Optional enrichment doesn't block authentication
- Enrichment latency < 2s p95

### Phase 6: Resilience & Circuit Breaking (Weeks 14-15)

**Objectives**:
- Implement circuit breaker for IdPs
- Retry logic with exponential backoff
- Fallback strategies
- Health monitoring

**Deliverables**:
- Circuit breaker implementation (Resilience4j)
- Per-IdP circuit breaker instances
- Retry configuration
- Health check endpoints
- Chaos testing

**Success Criteria**:
- Circuit opens after 5 failures
- Circuit closes after successful test request
- System remains available when IdP down
- No cascading failures

### Phase 7: Audit & Observability (Weeks 16-17)

**Objectives**:
- Implement audit event streaming
- Kafka integration
- Metrics collection
- Logging and tracing

**Deliverables**:
- AuditStreamerProvider implementation
- Kafka producer with buffering
- Prometheus metrics
- OpenTelemetry integration
- Grafana dashboards

**Success Criteria**:
- All federation events streamed to Kafka
- Metrics exposed on /metrics endpoint
- Distributed traces working
- Dashboards showing key metrics

### Phase 8: Admin UI & Documentation (Weeks 18-19)

**Objectives**:
- Admin UI for IdP and rule management
- API documentation
- User guide
- Operations runbook

**Deliverables**:
- React-based admin UI
- OpenAPI specification
- User documentation
- Operations guide
- Troubleshooting guide

**Success Criteria**:
- Can manage IdPs via UI
- Can test routing rules via UI
- Documentation complete and accurate
- Operations team trained

### Phase 9: Security Hardening (Week 20)

**Objectives**:
- Security audit
- Penetration testing
- Vulnerability remediation
- Compliance validation

**Deliverables**:
- Security audit report
- Penetration test results
- Remediation of findings
- Compliance checklist (GDPR, SOC2)

**Success Criteria**:
- No critical or high vulnerabilities
- Input validation comprehensive
- Secrets properly encrypted
- Audit logging complete

### Phase 10: Production Readiness (Weeks 21-22)

**Objectives**:
- Performance tuning
- Load testing at scale
- Deployment automation
- Monitoring setup

**Deliverables**:
- Optimized configuration
- Load test results (10k concurrent users)
- Helm charts / Terraform scripts
- Monitoring and alerting configured
- Runbook for operations

**Success Criteria**:
- System handles production load
- Deployment automated
- Monitoring comprehensive
- Operations team ready

## Migration Strategy

### For Existing Keycloak Deployments

**Step 1: Assessment**
- Inventory existing IdP configurations
- Document current authentication flows
- Identify custom authenticators

**Step 2: Parallel Deployment**
- Install Federation Hub alongside existing setup
- Configure Federation Hub with existing IdPs
- Test with subset of users

**Step 3: Gradual Migration**
- Route 10% of traffic through Federation Hub
- Monitor metrics and errors
- Increase to 50%, then 100%

**Step 4: Cutover**
- Disable old IdP configurations
- Remove custom authenticators
- Full traffic through Federation Hub

**Step 5: Optimization**
- Tune cache settings
- Optimize routing rules
- Add claim enrichment

### Rollback Plan

- Keep old IdP configurations disabled but not deleted
- Feature flag to disable Federation Hub
- Quick rollback via configuration change
- No data loss (all configs in database)

## Future Enhancements

### Phase 11+: Advanced Features

1. **Machine Learning for Routing**
   - Learn user patterns
   - Predict optimal IdP
   - Anomaly detection

2. **Multi-Factor Authentication Integration**
   - Step-up authentication based on risk
   - Adaptive MFA policies
   - Integration with MFA providers

3. **Identity Linking**
   - Link multiple IdP identities for same user
   - Cross-IdP session management
   - Unified user profile

4. **Advanced Analytics**
   - User journey analytics
   - Authentication funnel analysis
   - Business intelligence dashboards

5. **Self-Service Portal**
   - Users manage their IdP preferences
   - Account linking UI
   - Privacy controls

6. **GraphQL API**
   - Modern API for frontend integration
   - Real-time subscriptions for events
   - Efficient data fetching

## Conclusion

The Multi-IdP Federation Hub transforms Keycloak into an enterprise-grade IAM gateway capable of intelligently managing authentication across diverse IdP ecosystems. The design prioritizes:

- **Flexibility**: Dynamic configuration without restarts
- **Performance**: Sub-50ms routing decisions with caching
- **Resilience**: Circuit breakers and graceful degradation
- **Observability**: Comprehensive metrics and audit trails
- **Security**: Defense in depth with input validation and encryption

The phased implementation approach allows for incremental delivery of value while maintaining system stability. The architecture leverages Keycloak's SPI framework to extend functionality without modifying core code, ensuring compatibility with future Keycloak versions.

This design provides a solid foundation for organizations requiring sophisticated multi-IdP federation capabilities, particularly in banking, enterprise, and B2B SaaS environments.
