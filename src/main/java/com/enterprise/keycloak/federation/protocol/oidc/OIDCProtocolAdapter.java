package com.enterprise.keycloak.federation.protocol.oidc;

import com.enterprise.keycloak.federation.cache.CacheProvider;
import com.enterprise.keycloak.federation.protocol.*;
import com.enterprise.keycloak.federation.registry.IdPConfig;
import com.enterprise.keycloak.federation.router.AuthenticationContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.JWSKeySelector;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.entity.UrlEncodedFormEntity;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.NameValuePair;
import org.apache.hc.core5.http.message.BasicNameValuePair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

/**
 * OIDC protocol adapter implementing OpenID Connect authentication flows.
 * Supports authorization code flow, discovery document parsing, token validation, and PKCE.
 */
public class OIDCProtocolAdapter implements ProtocolAdapter {
    
    private static final Logger logger = LoggerFactory.getLogger(OIDCProtocolAdapter.class);
    private static final String PROTOCOL_TYPE = "oidc";
    private static final int DISCOVERY_CACHE_TTL = 3600; // 1 hour
    
    private final CloseableHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final CacheProvider cacheProvider;
    
    public OIDCProtocolAdapter(CacheProvider cacheProvider) {
        this.httpClient = HttpClients.createDefault();
        this.objectMapper = new ObjectMapper();
        this.cacheProvider = cacheProvider;
    }
    
    @Override
    public AuthenticationResult authenticate(AuthenticationContext context, IdPConfig idpConfig) throws ProtocolException {
        try {
            logger.debug("Starting OIDC authentication for IdP: {}", idpConfig.getId());
            
            // Get discovery document
            OIDCDiscoveryDocument discovery = getDiscoveryDocument(idpConfig);
            
            // In a real implementation, this would handle the full OAuth2 flow
            // For now, we'll return a placeholder result
            // The actual flow would involve:
            // 1. Redirect to authorization endpoint
            // 2. Handle callback with authorization code
            // 3. Exchange code for tokens
            // 4. Validate tokens
            
            return AuthenticationResult.builder()
                    .success(false)
                    .errorMessage("OIDC flow requires browser redirect - not implemented in this context")
                    .build();
                    
        } catch (Exception e) {
            logger.error("OIDC authentication failed for IdP: {}", idpConfig.getId(), e);
            throw new ProtocolException(PROTOCOL_TYPE, "AUTH_FAILED", "OIDC authentication failed", e);
        }
    }
    
    @Override
    public UserProfile getUserProfile(String accessToken, IdPConfig idpConfig) throws ProtocolException {
        try {
            logger.debug("Fetching user profile from userinfo endpoint for IdP: {}", idpConfig.getId());
            
            OIDCDiscoveryDocument discovery = getDiscoveryDocument(idpConfig);
            String userinfoEndpoint = discovery.getUserinfoEndpoint();
            
            if (userinfoEndpoint == null) {
                throw new ProtocolException(PROTOCOL_TYPE, "NO_USERINFO", "Userinfo endpoint not available");
            }
            
            HttpGet request = new HttpGet(userinfoEndpoint);
            request.setHeader("Authorization", "Bearer " + accessToken);
            
            return httpClient.execute(request, response -> {
                try {
                    if (response.getCode() != 200) {
                        throw new ProtocolException(PROTOCOL_TYPE, "USERINFO_FAILED", 
                                "Userinfo request failed with status: " + response.getCode());
                    }
                
                    @SuppressWarnings("unchecked")
                    Map<String, Object> claims = objectMapper.readValue(
                            response.getEntity().getContent(), Map.class);
                    
                    return mapClaimsToUserProfile(claims);
                } catch (ProtocolException e) {
                    throw new RuntimeException(e);
                }
            });
            
        } catch (IOException e) {
            logger.error("Failed to fetch user profile for IdP: {}", idpConfig.getId(), e);
            throw new ProtocolException(PROTOCOL_TYPE, "USERINFO_ERROR", "Failed to fetch user profile", e);
        }
    }
    
    @Override
    public void validateToken(String token, IdPConfig idpConfig) throws ProtocolException {
        try {
            logger.debug("Validating OIDC token for IdP: {}", idpConfig.getId());
            
            OIDCDiscoveryDocument discovery = getDiscoveryDocument(idpConfig);
            JWKSet jwkSet = getJWKSet(discovery);
            
            // Create JWT processor
            ConfigurableJWTProcessor<SecurityContext> jwtProcessor = new DefaultJWTProcessor<>();
            JWKSource<SecurityContext> keySource = new ImmutableJWKSet<>(jwkSet);
            JWSAlgorithm expectedAlgorithm = JWSAlgorithm.RS256;
            JWSKeySelector<SecurityContext> keySelector = new JWSVerificationKeySelector<>(expectedAlgorithm, keySource);
            jwtProcessor.setJWSKeySelector(keySelector);
            
            // Process and validate token
            JWTClaimsSet claimsSet = jwtProcessor.process(token, null);
            
            // Validate issuer
            String issuer = claimsSet.getIssuer();
            String expectedIssuer = discovery.getIssuer();
            if (!expectedIssuer.equals(issuer)) {
                throw new ProtocolException(PROTOCOL_TYPE, "INVALID_ISSUER", 
                        "Token issuer mismatch. Expected: " + expectedIssuer + ", Got: " + issuer);
            }
            
            // Validate expiry
            Date expirationTime = claimsSet.getExpirationTime();
            if (expirationTime != null && expirationTime.before(new Date())) {
                throw new ProtocolException(PROTOCOL_TYPE, "TOKEN_EXPIRED", "Token has expired");
            }
            
            // Validate audience if configured
            Map<String, Object> config = idpConfig.getConfig();
            if (config.containsKey("clientId")) {
                String expectedAudience = (String) config.get("clientId");
                List<String> audiences = claimsSet.getAudience();
                if (audiences == null || !audiences.contains(expectedAudience)) {
                    throw new ProtocolException(PROTOCOL_TYPE, "INVALID_AUDIENCE", 
                            "Token audience mismatch");
                }
            }
            
            logger.debug("Token validation successful for IdP: {}", idpConfig.getId());
            
        } catch (ProtocolException e) {
            throw e;
        } catch (Exception e) {
            logger.error("Token validation failed for IdP: {}", idpConfig.getId(), e);
            throw new ProtocolException(PROTOCOL_TYPE, "VALIDATION_ERROR", "Token validation failed", e);
        }
    }
    
    @Override
    public String getProtocolType() {
        return PROTOCOL_TYPE;
    }
    
    /**
     * Get OIDC discovery document with caching.
     */
    private OIDCDiscoveryDocument getDiscoveryDocument(IdPConfig idpConfig) throws ProtocolException {
        String cacheKey = "oidc:discovery:" + idpConfig.getId();
        
        // Try cache first
        Optional<OIDCDiscoveryDocument> cached = cacheProvider.get(cacheKey, OIDCDiscoveryDocument.class);
        if (cached.isPresent()) {
            logger.debug("Using cached discovery document for IdP: {}", idpConfig.getId());
            return cached.get();
        }
        
        // Fetch from IdP
        try {
            String discoveryUrl = getDiscoveryUrl(idpConfig);
            logger.debug("Fetching discovery document from: {}", discoveryUrl);
            
            HttpGet request = new HttpGet(discoveryUrl);
            
            OIDCDiscoveryDocument discovery = httpClient.execute(request, response -> {
                try {
                    if (response.getCode() != 200) {
                        throw new ProtocolException(PROTOCOL_TYPE, "DISCOVERY_FAILED",
                                "Discovery request failed with status: " + response.getCode());
                    }
                    
                    return objectMapper.readValue(response.getEntity().getContent(), OIDCDiscoveryDocument.class);
                } catch (ProtocolException e) {
                    throw new RuntimeException(e);
                }
            });
            
            // Cache the discovery document
            cacheProvider.put(cacheKey, discovery, java.time.Duration.ofSeconds(DISCOVERY_CACHE_TTL));
            
            return discovery;
            
        } catch (IOException e) {
            logger.error("Failed to fetch discovery document for IdP: {}", idpConfig.getId(), e);
            throw new ProtocolException(PROTOCOL_TYPE, "DISCOVERY_ERROR", 
                    "Failed to fetch discovery document", e);
        }
    }
    
    /**
     * Get JWK Set for token validation.
     */
    private JWKSet getJWKSet(OIDCDiscoveryDocument discovery) throws ProtocolException {
        try {
            String jwksUri = discovery.getJwksUri();
            if (jwksUri == null) {
                throw new ProtocolException(PROTOCOL_TYPE, "NO_JWKS_URI", "JWKS URI not available in discovery");
            }
            
            return JWKSet.load(URI.create(jwksUri).toURL());
            
        } catch (Exception e) {
            logger.error("Failed to load JWK Set from: {}", discovery.getJwksUri(), e);
            throw new ProtocolException(PROTOCOL_TYPE, "JWKS_ERROR", "Failed to load JWK Set", e);
        }
    }
    
    /**
     * Get discovery URL from IdP config.
     */
    private String getDiscoveryUrl(IdPConfig idpConfig) throws ProtocolException {
        Map<String, Object> config = idpConfig.getConfig();
        
        // Check if discovery URL is explicitly configured
        if (config.containsKey("discoveryUrl")) {
            return (String) config.get("discoveryUrl");
        }
        
        // Check if issuer is configured (can derive discovery URL)
        if (config.containsKey("issuer")) {
            String issuer = (String) config.get("issuer");
            return issuer + "/.well-known/openid-configuration";
        }
        
        throw new ProtocolException(PROTOCOL_TYPE, "NO_DISCOVERY_URL", 
                "Discovery URL or issuer not configured");
    }
    
    /**
     * Map OIDC claims to UserProfile.
     */
    private UserProfile mapClaimsToUserProfile(Map<String, Object> claims) {
        UserProfile.Builder builder = UserProfile.builder();
        
        if (claims.containsKey("sub")) {
            builder.userId((String) claims.get("sub"));
        }
        
        if (claims.containsKey("preferred_username")) {
            builder.username((String) claims.get("preferred_username"));
        } else if (claims.containsKey("email")) {
            builder.username((String) claims.get("email"));
        }
        
        if (claims.containsKey("email")) {
            builder.email((String) claims.get("email"));
        }
        
        if (claims.containsKey("email_verified")) {
            builder.emailVerified((Boolean) claims.get("email_verified"));
        }
        
        if (claims.containsKey("given_name")) {
            builder.firstName((String) claims.get("given_name"));
        }
        
        if (claims.containsKey("family_name")) {
            builder.lastName((String) claims.get("family_name"));
        }
        
        if (claims.containsKey("groups")) {
            Object groups = claims.get("groups");
            if (groups instanceof List) {
                @SuppressWarnings("unchecked")
                List<String> groupList = (List<String>) groups;
                builder.groups(groupList);
            }
        }
        
        // Add all claims as attributes
        builder.attributes(claims);
        
        return builder.build();
    }
    
    /**
     * Exchange authorization code for tokens.
     * Supports PKCE code_verifier parameter for enhanced security.
     */
    public Map<String, Object> exchangeCodeForTokens(String code, String redirectUri, IdPConfig idpConfig) 
            throws ProtocolException {
        return exchangeCodeForTokens(code, redirectUri, null, idpConfig);
    }
    
    /**
     * Exchange authorization code for tokens with PKCE support.
     *
     * @param code Authorization code from IdP
     * @param redirectUri Redirect URI used in authorization request
     * @param codeVerifier PKCE code verifier (optional, for PKCE flow)
     * @param idpConfig IdP configuration
     * @return Token response containing access_token, id_token, refresh_token
     * @throws ProtocolException if token exchange fails
     */
    public Map<String, Object> exchangeCodeForTokens(String code, String redirectUri, String codeVerifier, 
                                                      IdPConfig idpConfig) throws ProtocolException {
        try {
            OIDCDiscoveryDocument discovery = getDiscoveryDocument(idpConfig);
            String tokenEndpoint = discovery.getTokenEndpoint();
            
            Map<String, Object> config = idpConfig.getConfig();
            String clientId = (String) config.get("clientId");
            String clientSecret = (String) config.get("clientSecret");
            
            HttpPost request = new HttpPost(tokenEndpoint);
            
            List<NameValuePair> params = new ArrayList<>();
            params.add(new BasicNameValuePair("grant_type", "authorization_code"));
            params.add(new BasicNameValuePair("code", code));
            params.add(new BasicNameValuePair("redirect_uri", redirectUri));
            params.add(new BasicNameValuePair("client_id", clientId));
            
            // Add client secret for confidential clients
            if (clientSecret != null && !clientSecret.isEmpty()) {
                params.add(new BasicNameValuePair("client_secret", clientSecret));
            }
            
            // Add PKCE code verifier if provided
            if (codeVerifier != null && !codeVerifier.isEmpty()) {
                params.add(new BasicNameValuePair("code_verifier", codeVerifier));
                logger.debug("Including PKCE code_verifier in token exchange for IdP: {}", idpConfig.getId());
            }
            
            request.setEntity(new UrlEncodedFormEntity(params));
            
            return httpClient.execute(request, response -> {
                try {
                    if (response.getCode() != 200) {
                        throw new ProtocolException(PROTOCOL_TYPE, "TOKEN_EXCHANGE_FAILED",
                                "Token exchange failed with status: " + response.getCode());
                    }
                    
                    @SuppressWarnings("unchecked")
                    Map<String, Object> tokens = objectMapper.readValue(
                            response.getEntity().getContent(), Map.class);
                    
                    return tokens;
                } catch (ProtocolException e) {
                    throw new RuntimeException(e);
                }
            });
            
        } catch (IOException e) {
            logger.error("Token exchange failed for IdP: {}", idpConfig.getId(), e);
            throw new ProtocolException(PROTOCOL_TYPE, "TOKEN_EXCHANGE_ERROR", 
                    "Failed to exchange code for tokens", e);
        }
    }
    
    /**
     * Refresh access token using refresh token.
     */
    public Map<String, Object> refreshToken(String refreshToken, IdPConfig idpConfig) throws ProtocolException {
        try {
            OIDCDiscoveryDocument discovery = getDiscoveryDocument(idpConfig);
            String tokenEndpoint = discovery.getTokenEndpoint();
            
            Map<String, Object> config = idpConfig.getConfig();
            String clientId = (String) config.get("clientId");
            String clientSecret = (String) config.get("clientSecret");
            
            HttpPost request = new HttpPost(tokenEndpoint);
            
            List<NameValuePair> params = new ArrayList<>();
            params.add(new BasicNameValuePair("grant_type", "refresh_token"));
            params.add(new BasicNameValuePair("refresh_token", refreshToken));
            params.add(new BasicNameValuePair("client_id", clientId));
            if (clientSecret != null) {
                params.add(new BasicNameValuePair("client_secret", clientSecret));
            }
            
            request.setEntity(new UrlEncodedFormEntity(params));
            
            return httpClient.execute(request, response -> {
                try {
                    if (response.getCode() != 200) {
                        throw new ProtocolException(PROTOCOL_TYPE, "TOKEN_REFRESH_FAILED",
                                "Token refresh failed with status: " + response.getCode());
                    }
                
                    @SuppressWarnings("unchecked")
                    Map<String, Object> tokens = objectMapper.readValue(
                            response.getEntity().getContent(), Map.class);
                    
                    return tokens;
                } catch (ProtocolException e) {
                    throw new RuntimeException(e);
                }
            });
            
        } catch (IOException e) {
            logger.error("Token refresh failed for IdP: {}", idpConfig.getId(), e);
            throw new ProtocolException(PROTOCOL_TYPE, "TOKEN_REFRESH_ERROR", 
                    "Failed to refresh token", e);
        }
    }
    
    /**
     * Revoke token.
     */
    public void revokeToken(String token, String tokenTypeHint, IdPConfig idpConfig) throws ProtocolException {
        try {
            OIDCDiscoveryDocument discovery = getDiscoveryDocument(idpConfig);
            String revocationEndpoint = discovery.getRevocationEndpoint();
            
            if (revocationEndpoint == null) {
                logger.warn("Revocation endpoint not available for IdP: {}", idpConfig.getId());
                return;
            }
            
            Map<String, Object> config = idpConfig.getConfig();
            String clientId = (String) config.get("clientId");
            String clientSecret = (String) config.get("clientSecret");
            
            HttpPost request = new HttpPost(revocationEndpoint);
            
            List<NameValuePair> params = new ArrayList<>();
            params.add(new BasicNameValuePair("token", token));
            if (tokenTypeHint != null) {
                params.add(new BasicNameValuePair("token_type_hint", tokenTypeHint));
            }
            params.add(new BasicNameValuePair("client_id", clientId));
            if (clientSecret != null && !clientSecret.isEmpty()) {
                params.add(new BasicNameValuePair("client_secret", clientSecret));
            }
            
            request.setEntity(new UrlEncodedFormEntity(params));
            
            httpClient.execute(request, response -> {
                if (response.getCode() != 200) {
                    logger.warn("Token revocation returned status: {} for IdP: {}", 
                            response.getCode(), idpConfig.getId());
                }
                return null;
            });
            
        } catch (IOException e) {
            logger.error("Token revocation failed for IdP: {}", idpConfig.getId(), e);
            throw new ProtocolException(PROTOCOL_TYPE, "TOKEN_REVOCATION_ERROR", 
                    "Failed to revoke token", e);
        }
    }
    
    /**
     * Generate authorization URL for OAuth2/OIDC flow.
     * Supports PKCE for mobile/SPA clients.
     *
     * @param redirectUri Redirect URI for callback
     * @param state State parameter for CSRF protection
     * @param scopes Requested scopes
     * @param usePkce Whether to use PKCE flow
     * @param idpConfig IdP configuration
     * @return Authorization request containing URL and PKCE parameters
     * @throws ProtocolException if URL generation fails
     */
    public AuthorizationRequest buildAuthorizationUrl(String redirectUri, String state, List<String> scopes,
                                                       boolean usePkce, IdPConfig idpConfig) throws ProtocolException {
        try {
            OIDCDiscoveryDocument discovery = getDiscoveryDocument(idpConfig);
            String authorizationEndpoint = discovery.getAuthorizationEndpoint();
            
            if (authorizationEndpoint == null) {
                throw new ProtocolException(PROTOCOL_TYPE, "NO_AUTH_ENDPOINT", 
                        "Authorization endpoint not available");
            }
            
            Map<String, Object> config = idpConfig.getConfig();
            String clientId = (String) config.get("clientId");
            
            StringBuilder url = new StringBuilder(authorizationEndpoint);
            url.append("?response_type=code");
            url.append("&client_id=").append(URLEncoder.encode(clientId, StandardCharsets.UTF_8));
            url.append("&redirect_uri=").append(URLEncoder.encode(redirectUri, StandardCharsets.UTF_8));
            
            if (state != null && !state.isEmpty()) {
                url.append("&state=").append(URLEncoder.encode(state, StandardCharsets.UTF_8));
            }
            
            // Add scopes
            String scopeString = scopes != null && !scopes.isEmpty() 
                    ? String.join(" ", scopes) 
                    : "openid profile email";
            url.append("&scope=").append(URLEncoder.encode(scopeString, StandardCharsets.UTF_8));
            
            // PKCE support
            PKCEParams pkceParams = null;
            if (usePkce) {
                pkceParams = generatePKCEParams();
                url.append("&code_challenge=").append(URLEncoder.encode(pkceParams.getCodeChallenge(), StandardCharsets.UTF_8));
                url.append("&code_challenge_method=S256");
                logger.debug("Generated PKCE parameters for IdP: {}", idpConfig.getId());
            }
            
            return new AuthorizationRequest(url.toString(), state, pkceParams);
            
        } catch (Exception e) {
            logger.error("Failed to build authorization URL for IdP: {}", idpConfig.getId(), e);
            throw new ProtocolException(PROTOCOL_TYPE, "AUTH_URL_ERROR", 
                    "Failed to build authorization URL", e);
        }
    }
    
    /**
     * Generate PKCE parameters (code_verifier and code_challenge).
     * Uses SHA-256 for code challenge generation.
     *
     * @return PKCE parameters
     */
    public PKCEParams generatePKCEParams() {
        try {
            // Generate code verifier (43-128 characters, base64url encoded)
            SecureRandom secureRandom = new SecureRandom();
            byte[] codeVerifierBytes = new byte[32];
            secureRandom.nextBytes(codeVerifierBytes);
            String codeVerifier = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(codeVerifierBytes);
            
            // Generate code challenge using SHA-256
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] challengeBytes = digest.digest(codeVerifier.getBytes(StandardCharsets.UTF_8));
            String codeChallenge = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(challengeBytes);
            
            return new PKCEParams(codeVerifier, codeChallenge, "S256");
            
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 should always be available
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }
    
    /**
     * Check if IdP supports PKCE based on discovery document.
     *
     * @param idpConfig IdP configuration
     * @return true if PKCE is supported
     */
    public boolean supportsPKCE(IdPConfig idpConfig) {
        try {
            OIDCDiscoveryDocument discovery = getDiscoveryDocument(idpConfig);
            List<String> methods = discovery.getCodeChallengeMethodsSupported();
            return methods != null && (methods.contains("S256") || methods.contains("plain"));
        } catch (ProtocolException e) {
            logger.warn("Failed to check PKCE support for IdP: {}", idpConfig.getId(), e);
            return false;
        }
    }
    
    /**
     * PKCE parameters container.
     */
    public static class PKCEParams {
        private final String codeVerifier;
        private final String codeChallenge;
        private final String codeChallengeMethod;
        
        public PKCEParams(String codeVerifier, String codeChallenge, String codeChallengeMethod) {
            this.codeVerifier = codeVerifier;
            this.codeChallenge = codeChallenge;
            this.codeChallengeMethod = codeChallengeMethod;
        }
        
        public String getCodeVerifier() {
            return codeVerifier;
        }
        
        public String getCodeChallenge() {
            return codeChallenge;
        }
        
        public String getCodeChallengeMethod() {
            return codeChallengeMethod;
        }
    }
    
    /**
     * Authorization request container.
     */
    public static class AuthorizationRequest {
        private final String authorizationUrl;
        private final String state;
        private final PKCEParams pkceParams;
        
        public AuthorizationRequest(String authorizationUrl, String state, PKCEParams pkceParams) {
            this.authorizationUrl = authorizationUrl;
            this.state = state;
            this.pkceParams = pkceParams;
        }
        
        public String getAuthorizationUrl() {
            return authorizationUrl;
        }
        
        public String getState() {
            return state;
        }
        
        public PKCEParams getPkceParams() {
            return pkceParams;
        }
        
        public boolean hasPKCE() {
            return pkceParams != null;
        }
    }
    
    @Override
    public void close() {
        // Close HTTP client if needed
        if (httpClient != null) {
            try {
                httpClient.close();
            } catch (Exception e) {
                logger.warn("Error closing HTTP client", e);
            }
        }
    }
}
