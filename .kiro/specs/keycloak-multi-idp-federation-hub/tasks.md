# Implementation Plan

- [x] 1. Setup project structure and core infrastructure





  - Initialize Maven/Gradle project with Keycloak SPI dependencies (Keycloak 23.x+)
  - Configure build system for JAR packaging with META-INF/services for SPI registration
  - Setup database migration framework (Liquibase/Flyway) for schema management
  - Create base package structure: router, registry, enricher, audit, protocol adapters
  - Configure logging framework (SLF4J with Logback) with JSON structured logging
  - _Requirements: 2.1, 2.5_

- [x] 2. Implement database schema and JPA entities





  - [x] 2.1 Create database migration scripts for core tables


    - Write SQL migration for `federation_idp_config` table with indexes
    - Write SQL migration for `federation_routing_rule` table with foreign keys
    - Write SQL migration for `federation_enrichment_config` table
    - Write SQL migration for `federation_audit_event` table (optional local storage)
    - _Requirements: 2.1, 2.2, 2.3, 3.1, 4.1, 6.1_
  - [x] 2.2 Implement JPA entities for federation tables


    - Create `FederationIdPConfigEntity` with JSON converters for config and mappers
    - Create `FederationRoutingRuleEntity` with conditions JSON field
    - Create `FederationEnrichmentConfigEntity` with headers and mapping JSON
    - Create `FederationAuditEventEntity` with details JSON field
    - Add JPA lifecycle callbacks for createdAt/updatedAt timestamps
    - _Requirements: 2.1, 2.2, 2.3, 3.1, 4.1, 6.1_
  - [x] 2.3 Create repository interfaces for data access


    - Implement `FederationIdPConfigRepository` with findByRealmAndEnabled query
    - Implement `FederationRoutingRuleRepository` with findByRealmOrderByPriorityDesc
    - Implement `FederationEnrichmentConfigRepository` with findByRealmAndEnabled
    - Add custom query methods for filtering and pagination
    - _Requirements: 2.1, 2.2, 2.3, 3.1, 4.1_

- [x] 3. Build Federation Router core engine





  - [x] 3.1 Implement AuthenticationContext model and Context Parser


    - Create `AuthenticationContext` class with email domain, client ID, headers, IP, timestamp
    - Implement `ContextParser` to extract context from Keycloak `AuthenticationFlowContext`
    - Add email domain normalization (lowercase, trim whitespace)
    - Parse custom headers (X-Partner, X-Tenant) from HTTP request
    - Extract client ID from OAuth2/OIDC authentication request
    - _Requirements: 1.1, 1.5, 9.1_
  - [x] 3.2 Implement routing rule model and DSL parser


    - Create `RoutingRule`, `Condition`, and `IdPSelectionResult` domain models
    - Implement DSL parser for YAML/JSON rule definitions
    - Support condition types: email_domain, client_id, header, ip_range, time_window
    - Support operators: equals, contains, in, matches (regex), between
    - Validate rule syntax and return detailed validation errors
    - _Requirements: 3.1, 3.2, 3.3, 3.4, 3.5_
  - [x] 3.3 Implement Rule Evaluator with logical operators


    - Create `RuleEvaluator` to match conditions against authentication context
    - Implement condition matching for each operator type
    - Support logical operators (AND, OR, NOT) for combining conditions
    - Implement priority-based rule ordering (highest priority first)
    - Return matched rule with reason for selection
    - _Requirements: 1.2, 1.3, 3.2, 3.3, 3.4, 3.5_
  - [x] 3.4 Implement FederationRouterProvider SPI


    - Create `FederationRouterProvider` interface extending Keycloak Provider
    - Implement `selectIdP()` method with rule evaluation logic
    - Implement `evaluateRules()` for testing without execution
    - Implement `getDefaultIdP()` fallback mechanism
    - Add error handling with fallback to default IdP
    - _Requirements: 1.1, 1.2, 1.3, 1.4, 3.6_
  - [x] 3.5 Create custom Authenticator for flow interception


    - Implement `FederationHubAuthenticator` extending Keycloak Authenticator SPI
    - Hook into authentication flow before IdP selection
    - Delegate to FederationRouterProvider for IdP selection
    - Redirect user to selected IdP with proper OIDC/SAML parameters
    - Handle authentication flow continuation after IdP callback
    - _Requirements: 1.1, 1.2, 1.3, 1.4, 1.5_

- [x] 4. Implement Dynamic IdP Registry with REST API





  - [x] 4.1 Create IdP configuration models and validation


    - Create `IdPConfig`, `IdPConfigRequest`, `IdPTestResult` DTOs
    - Implement JSON Schema validation for OIDC, SAML, LDAP configurations
    - Validate required fields: protocol, authorizationUrl/tokenUrl for OIDC, etc.
    - Validate URL formats and prevent SSRF attacks
    - Add validation for mapper configurations
    - _Requirements: 2.1, 2.2, 2.5, 8.1, 8.2, 8.3_
  - [x] 4.2 Implement DynamicIdPRegistry provider


    - Create `DynamicIdPRegistry` interface extending Keycloak Provider
    - Implement `registerIdP()` with validation and persistence
    - Implement `updateIdP()` with optimistic locking
    - Implement `deleteIdP()` with cascade handling for routing rules
    - Implement `getIdP()` and `listIdPs()` with caching
    - Implement `testIdP()` for connectivity testing
    - _Requirements: 2.1, 2.2, 2.3, 2.4, 2.5_
  - [x] 4.3 Create REST API endpoints for IdP management


    - Implement `FederationHubResource` extending RealmResourceProvider
    - Create POST /federation-hub/idps endpoint for registration
    - Create GET /federation-hub/idps endpoint for listing
    - Create GET /federation-hub/idps/{idpId} endpoint for retrieval
    - Create PUT /federation-hub/idps/{idpId} endpoint for updates
    - Create DELETE /federation-hub/idps/{idpId} endpoint for deletion
    - Create POST /federation-hub/idps/{idpId}/test endpoint for testing
    - Add proper error responses with validation details
    - _Requirements: 2.1, 2.2, 2.3, 2.4, 10.1_
  - [x] 4.4 Create REST API endpoints for routing rules management


    - Create POST /federation-hub/rules endpoint for rule creation
    - Create GET /federation-hub/rules endpoint for listing with priority ordering
    - Create PUT /federation-hub/rules/{ruleId} endpoint for updates
    - Create DELETE /federation-hub/rules/{ruleId} endpoint for deletion
    - Create POST /federation-hub/rules/test endpoint for rule testing
    - Return rule evaluation results with matched rule and reason
    - _Requirements: 3.1, 3.2, 3.3, 10.3, 10.4_

- [x] 5. Implement cache layer for performance




  - [x] 5.1 Create cache abstraction and Redis integration


    - Create `CacheProvider` interface with get, put, invalidate, refresh methods
    - Implement `RedisCacheProvider` using Jedis or Lettuce client
    - Implement `InfinispanCacheProvider` using Keycloak's Infinispan connection
    - Implement `LocalCacheProvider` using Caffeine for in-memory caching
    - Add cache key generation utilities for IdP metadata, rules, discovery docs
    - _Requirements: 5.1, 5.4, 5.5_
  - [x] 5.2 Implement multi-tier caching strategy


    - Implement Tier 1 local cache (Caffeine) with 60s TTL and 1000 entry limit
    - Implement Tier 2 distributed cache (Redis/Infinispan) with configurable TTL
    - Implement cache-aside pattern with database as source of truth
    - Add cache warming on startup for frequently accessed data
    - _Requirements: 5.1, 5.4_
  - [x] 5.3 Implement cache refresh and invalidation


    - Implement background refresh 30 seconds before expiry
    - Implement stale-while-revalidate pattern for resilience
    - Implement pub/sub for cache invalidation across cluster nodes
    - Add retry logic for cache refresh failures (max 3 attempts)
    - Implement graceful degradation when cache unavailable
    - _Requirements: 5.2, 5.3, 5.5_

- [x] 6. Implement protocol adapters for multi-IdP support






  - [x] 6.1 Create protocol adapter abstraction

    - Create `ProtocolAdapter` interface with authenticate, getUserProfile, validateToken
    - Create `AuthenticationResult` and `UserProfile` domain models
    - Create `ProtocolAdapterFactory` SPI for adapter registration
    - _Requirements: 8.1, 8.2, 8.3_


  - [x] 6.2 Implement OIDC protocol adapter





    - Implement `OIDCProtocolAdapter` with authorization code flow
    - Implement OIDC discovery document parsing and caching
    - Implement token validation (signature, expiry, issuer, audience)
    - Implement userinfo endpoint integration for additional claims
    - Add PKCE support for mobile/SPA clients


    - Handle token refresh and revocation
    - _Requirements: 8.1, 8.4_
  - [x] 6.3 Implement SAML protocol adapter








    - Implement `SAMLProtocolAdapter` with SAML 2.0 Web SSO profile
    - Implement SAML metadata parsing and validation
    - Implement SAML assertion validation (signature, conditions, audience, timestamps)


    - Implement attribute extraction from SAML assertions
    - Add support for encrypted assertions and signed responses
    - Handle certificate-based trust validation
    - _Requirements: 8.2, 8.5, 9.3_
  - [x] 6.4 Implement LDAP protocol adapter





    - Implement `LDAPProtocolAdapter` with bind authentication
    - Implement LDAP connection pooling with configurable pool size
    - Implement user search with configurable base DN and filters
    - Implement attribute retrieval and mapping
    - Add TLS/SSL support for secure connections
    - Implement failover to secondary LDAP servers
    - _Requirements: 8.3_

- [x] 7. Implement Token Mapper and Claim Enricher













  - [x] 7.1 Create token mapping engine

    - Create `TokenMapper` with attribute mapping configuration
    - Implement JSONPath expression evaluation for nested structures
    - Implement type conversion (string, number, boolean, array)
    - Support default values for missing attributes

    - Map IdP-specific attributes to Keycloak user model
    - _Requirements: 8.4, 8.5_
  - [x] 7.2 Implement Claim Enricher provider

    - Create `ClaimEnricherProvider` interface with enrichClaims methods
    - Implement HTTP client for external API calls with timeout (3s default)
    - Implement async enrichment with CompletableFuture
    - Implement parallel API calls for multiple enrichers
    - Merge enrichment responses into token claims
    - _Requirements: 4.1, 4.3_

  - [x] 7.3 Add enrichment configuration and error handling


    - Implement enrichment configuration parsing from database
    - Add optional vs required enrichment handling
    - Implement timeout handling with graceful degradation
    - Add retry logic with exponential backoff (max 2 attempts)
    - Cache enrichment responses per session (5 minute TTL)
    - _Requirements: 4.2, 4.5_

- [x] 8. Implement Circuit Breaker and resilience patterns




  - [x] 8.1 Integrate Resilience4j library


    - Add Resilience4j dependencies (circuit breaker, retry, timeout)
    - Create `ResilienceProvider` SPI for circuit breaker management
    - Configure circuit breaker per IdP with failure threshold (5 failures)
    - Configure timeout (30 seconds) and success threshold (2 successes)
    - _Requirements: 7.1, 7.2, 7.3, 7.4_


  - [x] 8.2 Implement circuit breaker for IdP communication





    - Wrap IdP authentication calls with circuit breaker
    - Implement state transitions (CLOSED -> OPEN -> HALF_OPEN -> CLOSED)
    - Implement fallback strategies (alternative IdP, cached profile, error)


    - Emit alerts when circuit opens
    - _Requirements: 7.1, 7.2, 7.3, 7.4, 7.5_
  - [x] 8.3 Implement circuit breaker for enrichment APIs





    - Wrap enrichment API calls with circuit breaker
    - Configure per-API circuit breaker instances
    - Implement optional enrichment bypass when circuit open
    - Use cached enrichment data when available
    - _Requirements: 4.2, 4.5, 7.1_

- [x] 9. Implement audit streaming and observability



  - [x] 9.1 Create audit event model and streamer provider


    - Create `FederationEvent` model with event types and schema
    - Create `AuditStreamerProvider` interface with streamEvent methods
    - Implement event buffering (max 1000 events) with overflow handling
    - Add correlation ID generation for distributed tracing
    - _Requirements: 6.1, 6.3, 6.4, 6.5_

  - [x] 9.2 Implement Kafka integration for event streaming

    - Implement `KafkaAuditStreamer` with Kafka producer
    - Configure topic names, serialization (JSON/Avro), and async sending
    - Implement at-least-once delivery with retry
    - Add buffer flush on interval (5 seconds) or size threshold
    - Handle Kafka unavailability with local file backup
    - _Requirements: 6.2, 6.3_
  - [x] 9.3 Implement EventListener SPI integration


    - Create `FederationEventListener` extending EventListenerProvider
    - Hook into Keycloak event system for authentication events
    - Emit federation-specific events (route decision, auth success/failure, enrichment)
    - Add event filtering and sampling for high-volume scenarios
    - _Requirements: 6.1, 6.5_
  - [x] 9.4 Implement Prometheus metrics


    - Add Micrometer dependencies for metrics collection
    - Expose metrics: routing decisions, IdP authentications, latency percentiles
    - Expose circuit breaker metrics: state, failure count, last failure
    - Expose cache metrics: hit ratio, evictions, size
    - Expose enrichment metrics: calls, latency, errors
    - Create /metrics endpoint for Prometheus scraping
    - _Requirements: 10.2, 7.5_
  - [x] 9.5 Implement distributed tracing with OpenTelemetry


    - Add OpenTelemetry dependencies and configuration
    - Create spans for routing decision, IdP communication, enrichment calls
    - Propagate trace context through authentication flow
    - Export traces to Jaeger/Zipkin
    - _Requirements: 6.4_

- [x] 10. Implement B2B partner federation features





  - [x] 10.1 Add partner-specific routing with custom headers


    - Extend Context Parser to extract X-Partner header
    - Add header-based routing conditions to Rule Evaluator
    - Implement priority routing for partner-specific rules
    - _Requirements: 1.5, 9.1_
  - [x] 10.2 Generate unique callback URLs for partner IdPs


    - Implement callback URL generation for OIDC redirect_uri
    - Implement callback URL generation for SAML ACS URL
    - Store callback URLs in IdP configuration
    - Validate callback URLs on authentication response
    - _Requirements: 9.2_
  - [x] 10.3 Implement certificate-based trust for SAML partners


    - Add certificate storage in IdP configuration
    - Implement certificate validation for SAML assertions
    - Support certificate rotation via API
    - Add certificate expiry monitoring and alerts
    - _Requirements: 9.3_
  - [x] 10.4 Implement session isolation for partner users


    - Add partner identifier to user session attributes
    - Implement session validation to prevent cross-partner access
    - Add partner-specific token claims
    - _Requirements: 9.5_

- [x] 11. Create administrative monitoring endpoints






  - [x] 11.1 Implement IdP status and health endpoints





    - Create GET /federation-hub/idps/status endpoint with health indicators
    - Include circuit breaker state, last authentication time, error rate


    - Add connectivity test results and metadata refresh status
    - _Requirements: 10.1, 7.5_
  - [x] 11.2 Implement metrics aggregation endpoint


    - Create GET /federation-hub/metrics endpoint with aggregated metrics
    - Return authentication counts by IdP, latency percentiles, cache hit ratio
    - Include circuit breaker states and enrichment statistics
    - _Requirements: 10.2_
  - [x] 11.3 Implement configuration audit logging




    - Log all IdP configuration changes with admin identity
    - Log all routing rule changes with timestamps
    - Store audit logs in database and stream to external systems
    - _Requirements: 10.5_

- [x] 12. Build deployment artifacts and documentation





  - [x] 12.1 Create JAR packaging with SPI registration


    - Configure Maven/Gradle to package extension as single JAR
    - Create META-INF/services files for all SPI implementations
    - Include database migration scripts in JAR resources
    - Add default configuration file (config/default-config.yaml)
    - _Requirements: All_
  - [x] 12.2 Create deployment configuration templates


    - Create environment variable templates for configuration
    - Create keycloak.conf snippets for SPI configuration
    - Create Docker Compose example with Keycloak, Redis, Kafka, PostgreSQL
    - Create Kubernetes Helm chart for production deployment
    - _Requirements: All_
  - [x] 12.3 Write API documentation


    - Generate OpenAPI specification for REST endpoints
    - Document all API endpoints with request/response examples
    - Document error codes and troubleshooting guide
    - Create Postman collection for API testing
    - _Requirements: 2.1, 2.2, 3.1, 10.1, 10.2, 10.3, 10.4_
  - [x] 12.4 Write operations guide


    - Document installation and configuration steps
    - Create runbook for common operations (add IdP, update rules, troubleshoot)
    - Document monitoring and alerting setup
    - Create disaster recovery procedures
    - _Requirements: All_
