package com.enterprise.keycloak.federation.router;

import com.enterprise.keycloak.federation.liquibase.FederationLiquibaseProvider;
import org.jboss.logging.Logger;
import org.keycloak.Config;
import org.keycloak.authentication.Authenticator;
import org.keycloak.authentication.AuthenticatorFactory;
import org.keycloak.models.AuthenticationExecutionModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.ProviderConfigProperty;

import java.util.Collections;
import java.util.List;

/**
 * Factory for creating FederationHubAuthenticator instances.
 * Registers the authenticator with Keycloak's authentication SPI.
 */
public class FederationHubAuthenticatorFactory implements AuthenticatorFactory {
    
    private static final Logger logger = Logger.getLogger(FederationHubAuthenticatorFactory.class);
    public static final String PROVIDER_ID = "federation-hub-authenticator";
    private static final String DISPLAY_TYPE = "Federation Hub Router";
    private static final String HELP_TEXT = "Routes users to appropriate IdP based on federation rules";
    private static final AuthenticationExecutionModel.Requirement[] REQUIREMENT_CHOICES = {
        AuthenticationExecutionModel.Requirement.REQUIRED,
        AuthenticationExecutionModel.Requirement.ALTERNATIVE,
        AuthenticationExecutionModel.Requirement.DISABLED
    };
    private static boolean migrationRun = false;
    
    @Override
    public String getDisplayType() {
        return DISPLAY_TYPE;
    }
    
    @Override
    public String getReferenceCategory() {
        return "federation";
    }
    
    @Override
    public boolean isConfigurable() {
        return false;
    }
    
    @Override
    public AuthenticationExecutionModel.Requirement[] getRequirementChoices() {
        return REQUIREMENT_CHOICES;
    }
    
    @Override
    public boolean isUserSetupAllowed() {
        return false;
    }
    
    @Override
    public String getHelpText() {
        return HELP_TEXT;
    }
    
    @Override
    public List<ProviderConfigProperty> getConfigProperties() {
        return Collections.emptyList();
    }
    
    @Override
    public Authenticator create(KeycloakSession session) {
        runMigrationsIfNeeded(session);
        return new FederationHubAuthenticator();
    }
    
    private void runMigrationsIfNeeded(KeycloakSession session) {
        if (!migrationRun) {
            synchronized (FederationHubAuthenticatorFactory.class) {
                if (!migrationRun) {
                    logger.info("Running Federation Hub database migrations");
                    try {
                        FederationLiquibaseProvider provider = new FederationLiquibaseProvider(session);
                        provider.update();
                        migrationRun = true;
                        logger.info("Federation Hub database migrations completed");
                    } catch (Exception e) {
                        logger.errorf(e, "Failed to run database migrations");
                    }
                }
            }
        }
    }
    
    @Override
    public void init(Config.Scope config) {
        // Initialization if needed
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // Post-initialization if needed
    }
    
    @Override
    public void close() {
        // Cleanup if needed
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
