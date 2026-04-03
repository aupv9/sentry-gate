package com.enterprise.keycloak.federation.session;

import org.keycloak.models.ClientSessionContext;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.ProtocolMapperModel;
import org.keycloak.models.UserSessionModel;
import org.keycloak.protocol.oidc.mappers.*;
import org.keycloak.provider.ProviderConfigProperty;
import org.keycloak.representations.IDToken;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Protocol mapper that adds partner-specific claims to tokens.
 * Adds partner_id, partner_domain, partner_idp, and partner_isolation claims
 * for B2B partner users.
 */
public class PartnerClaimsMapper extends AbstractOIDCProtocolMapper 
        implements OIDCAccessTokenMapper, OIDCIDTokenMapper, UserInfoTokenMapper {
    
    public static final String PROVIDER_ID = "federation-partner-claims-mapper";
    private static final String DISPLAY_NAME = "Federation Partner Claims";
    private static final String HELP_TEXT = "Adds partner-specific claims to tokens for B2B partner users";
    
    private static final List<ProviderConfigProperty> configProperties = new ArrayList<>();
    
    static {
        // No configuration needed - mapper automatically detects partner sessions
    }
    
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
    
    @Override
    protected void setClaim(IDToken token, ProtocolMapperModel mappingModel, 
                           UserSessionModel userSession, KeycloakSession keycloakSession,
                           ClientSessionContext clientSessionCtx) {
        // Get partner claims from session
        Map<String, Object> partnerClaims = SessionIsolationManager.getPartnerClaims(userSession);
        
        if (partnerClaims.isEmpty()) {
            // No partner information in session
            return;
        }
        
        // Add partner claims to token
        for (Map.Entry<String, Object> entry : partnerClaims.entrySet()) {
            token.getOtherClaims().put(entry.getKey(), entry.getValue());
        }
    }
    
    public static ProtocolMapperModel create(String name, boolean accessToken, boolean idToken, boolean userInfo) {
        ProtocolMapperModel mapper = new ProtocolMapperModel();
        mapper.setName(name);
        mapper.setProtocolMapper(PROVIDER_ID);
        mapper.setProtocol("openid-connect");
        
        Map<String, String> config = mapper.getConfig();
        if (accessToken) {
            config.put(OIDCAttributeMapperHelper.INCLUDE_IN_ACCESS_TOKEN, "true");
        }
        if (idToken) {
            config.put(OIDCAttributeMapperHelper.INCLUDE_IN_ID_TOKEN, "true");
        }
        if (userInfo) {
            config.put(OIDCAttributeMapperHelper.INCLUDE_IN_USERINFO, "true");
        }
        
        return mapper;
    }
}
