# Project Structure Overview

This document provides an overview of the Keycloak Multi-IdP Federation Hub project structure created in Task 1.

## Build System

**Maven Project** configured with:
- Java 17 target
- Keycloak 23.0.7 SPI dependencies
- Liquibase 4.25.1 for database migrations
- SLF4J 2.0.9 + Logback 1.4.14 for logging
- Logstash encoder for JSON structured logging
- JUnit 5, Mockito, AssertJ for testing
- Lombok for reducing boilerplate
- Jackson for JSON processing

## Package Structure

### Core Packages

1. **`com.enterprise.keycloak.federation.router`**
   - Federation routing and policy engine
   - Context parsing and rule evaluation
   - IdP selection logic

2. **`com.enterprise.keycloak.federation.registry`**
   - Dynamic IdP registry management
   - IdP configuration validation
   - Runtime registration/deregistration

3. **`com.enterprise.keycloak.federation.enricher`**
   - Token mapper for attribute transformation
   - Claim enricher for external API integration
   - Async enrichment with timeout handling

4. **`com.enterprise.keycloak.federation.audit`**
   - Audit event streaming
   - Kafka/Elasticsearch integration
   - Event listener SPI implementation

5. **`com.enterprise.keycloak.federation.protocol`**
   - Protocol adapter abstraction
   - OIDC, SAML, LDAP adapters
   - Unified authentication interface

6. **`com.enterprise.keycloak.federation.cache`**
   - Multi-tier caching strategy
   - Redis/Infinispan integration
   - Local cache with Caffeine

7. **`com.enterprise.keycloak.federation.resilience`**
   - Circuit breaker implementation
   - Resilience4j integration
   - Fallback strategies

8. **`com.enterprise.keycloak.federation.model`**
   - JPA entities for database tables
   - Domain models
   - DTOs for API requests/responses

9. **`com.enterprise.keycloak.federation.rest`**
   - REST API endpoints
   - IdP management operations
   - Routing rules management
   - Metrics endpoints

10. **`com.enterprise.keycloak.federation.util`**
    - Common utilities
    - JSON helpers
    - Validation utilities

## Database Migration Framework

**Liquibase** configured with:
- Master changelog: `db/changelog/db.changelog-master.xml`
- Versioned changesets in: `db/changelog/changes/`
- Initial schema placeholder: `001-initial-schema.xml`

Migration structure ready for:
- `federation_idp_config` table
- `federation_routing_rule` table
- `federation_enrichment_config` table
- `federation_audit_event` table

## SPI Registration

META-INF/services files created for:
1. **`org.keycloak.authentication.AuthenticatorFactory`**
   - Federation Hub Authenticator (Task 3.5)

2. **`org.keycloak.services.resource.RealmResourceProviderFactory`**
   - REST API Resource Provider (Task 4.3)

3. **`org.keycloak.events.EventListenerProviderFactory`**
   - Event Listener for audit streaming (Task 9.3)

## Logging Configuration

**Logback** with JSON structured logging:
- Console appender with Logstash JSON encoder
- File appender with daily rotation
- Async appender for performance
- MDC context for correlation tracking
- Component-specific log levels

Log fields included:
- `correlationId`
- `userId`
- `realmId`
- `clientId`
- `idpId`
- `eventType`

## Configuration

**Default configuration** (`config/default-config.yaml`) includes:
- Federation hub enable/disable
- Routing configuration
- Cache settings (local, Redis, Infinispan)
- Enrichment configuration
- Circuit breaker settings
- Audit and event streaming
- Protocol adapter settings
- Logging configuration
- Metrics configuration
- Database migration settings

## Testing Infrastructure

- JUnit 5 for unit testing
- Mockito for mocking
- AssertJ for fluent assertions
- Test logging configuration
- Sample project structure test

## Documentation

1. **README.md** - Project overview and quick start
2. **SETUP.md** - Detailed setup and development guide
3. **PROJECT_STRUCTURE.md** - This file
4. **Package-info files** - Documentation for each package

## Build Artifacts

Maven configured to produce:
- JAR file: `keycloak-federation-hub.jar`
- Includes all resources and META-INF/services
- Ready for deployment to Keycloak providers directory

## Next Steps

The project structure is now ready for implementation:

1. **Task 2**: Implement database schema and JPA entities
2. **Task 3**: Build Federation Router core engine
3. **Task 4**: Implement Dynamic IdP Registry with REST API
4. **Task 5**: Implement cache layer for performance
5. **Task 6**: Implement protocol adapters
6. **Task 7**: Implement Token Mapper and Claim Enricher
7. **Task 8**: Implement Circuit Breaker
8. **Task 9**: Implement audit streaming
9. **Task 10**: Implement B2B partner federation
10. **Task 11**: Create administrative monitoring endpoints
11. **Task 12**: Build deployment artifacts and documentation

## File Count Summary

- **Java packages**: 10 packages created
- **Resource files**: 7 configuration files
- **SPI registrations**: 3 service files
- **Documentation**: 4 markdown files
- **Build configuration**: 1 pom.xml
- **Test infrastructure**: 2 test files

Total: 27+ files created for project foundation
