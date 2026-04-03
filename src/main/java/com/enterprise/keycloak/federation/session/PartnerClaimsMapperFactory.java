package com.enterprise.keycloak.federation.session;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.protocol.ProtocolMapper;
import org.keycloak.protocol.oidc.mappers.AbstractOIDCProtocolMapper;
import org.keycloak.protocol.oidc.mappers.OIDCAccessTokenMapper;
import org.keycloak.protocol.oidc.mappers.OIDCIDTokenMapper;
import org.keycloak.protocol.oidc.mappers.UserInfoTokenMapper;
import org.keycloak.provider.ProviderConfigProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * Factory for PartnerClaimsMapper.
 */
public class PartnerClaimsMapperFactory extends AbstractOIDCProtocolMapper 
        implements OIDCAccessTokenMapper, OIDCIDTokenMapper, UserInfoTokenMapper {
    
    public static final String PROVIDER_ID = "federation-partner-claims-mapper";
    private static final String DISPLAY_NAME = "Federation Partner Claims";
    private static final String HELP_TEXT = "Adds partner-specific claims to tokens for B2B partner users";
    
    private static final List<ProviderConfigProperty> configProperties = new ArrayList<>();
    
    @Override
    public String getDisplayCategory() {
        return TOKEN_MAPPER_CATEGORY;
    }
    
    @Override
    public String getDisplayType() {
        return DISPLAY_NAME;
    }
    
    @Override
    public String getHelpText() {
        return HELP_TEXT;
    }
    
    @Override
    public List<ProviderConfigProperty> getConfigProperties() {
        return configProperties;
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
    
    public ProtocolMapper createMapper(KeycloakSession session) {
        return new PartnerClaimsMapper();
    }
    
    @Override
    public void init(Config.Scope config) {
        // No initialization needed
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // No post-initialization needed
    }
    
    @Override
    public void close() {
        // No cleanup needed
    }
}
