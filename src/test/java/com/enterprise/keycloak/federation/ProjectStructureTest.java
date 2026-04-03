package com.enterprise.keycloak.federation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Basic test to verify project structure and dependencies are correctly set up.
 */
@DisplayName("Project Structure Tests")
class ProjectStructureTest {

    @Test
    @DisplayName("Should verify project packages exist")
    void shouldVerifyProjectPackagesExist() {
        // Verify that the main package structure is accessible
        Package mainPackage = Package.getPackage("com.enterprise.keycloak.federation");
        assertThat(mainPackage).isNotNull();
    }

    @Test
    @DisplayName("Should verify router package exists")
    void shouldVerifyRouterPackageExists() {
        Package routerPackage = Package.getPackage("com.enterprise.keycloak.federation.router");
        assertThat(routerPackage).isNotNull();
    }

    @Test
    @DisplayName("Should verify registry package exists")
    void shouldVerifyRegistryPackageExists() {
        Package registryPackage = Package.getPackage("com.enterprise.keycloak.federation.registry");
        assertThat(registryPackage).isNotNull();
    }

    @Test
    @DisplayName("Should verify enricher package exists")
    void shouldVerifyEnricherPackageExists() {
        Package enricherPackage = Package.getPackage("com.enterprise.keycloak.federation.enricher");
        assertThat(enricherPackage).isNotNull();
    }

    @Test
    @DisplayName("Should verify audit package exists")
    void shouldVerifyAuditPackageExists() {
        Package auditPackage = Package.getPackage("com.enterprise.keycloak.federation.audit");
        assertThat(auditPackage).isNotNull();
    }

    @Test
    @DisplayName("Should verify protocol package exists")
    void shouldVerifyProtocolPackageExists() {
        Package protocolPackage = Package.getPackage("com.enterprise.keycloak.federation.protocol");
        assertThat(protocolPackage).isNotNull();
    }
}
