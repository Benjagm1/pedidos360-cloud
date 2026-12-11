package com.pedidos360.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Propiedades centralizadas de seguridad OAuth2 / JWT para Amazon Cognito.
 * Reutilizable en los 8 microservicios de la plataforma Pedidos360.
 */
@ConfigurationProperties(prefix = "pedidos360.security")
public class CognitoSecurityProperties {

    /**
     * Issuer URI del User Pool de Amazon Cognito.
     * Ejemplo: https://cognito-idp.us-east-1.amazonaws.com/us-east-1_XXXXXXXXX
     */
    private String issuerUri = "https://cognito-idp.us-east-1.amazonaws.com/us-east-1_PLACEHOLDER";

    /**
     * Override opcional del endpoint JWKS. Si está vacío se deriva automáticamente
     * como {issuerUri}/.well-known/jwks.json.
     */
    private String jwkSetUri;

    /**
     * App Client ID de Amazon Cognito (opcional para validación estricta de client_id / aud).
     */
    private String clientId;

    /**
     * Habilita la validación estricta de client_id (Access Token) o aud (ID Token).
     */
    private boolean validateClientId = false;

    /**
     * Tipos de token Cognito permitidos (claim token_use: "access" y/o "id").
     */
    private List<String> allowedTokenUses = new ArrayList<>(List.of("access", "id"));

    /**
     * Orígenes permitidos para CORS (API Gateway, CloudFront, Frontends locales).
     */
    private List<String> allowedOrigins = new ArrayList<>(List.of(
            "http://localhost:5173",
            "http://localhost:4200",
            "http://127.0.0.1:5173"
    ));

    /**
     * Rutas públicas sin autenticación JWT (OpenAPI/Swagger y Healthchecks).
     */
    private List<String> publicPaths = new ArrayList<>(List.of(
            "/doc/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/actuator/health/**",
            "/actuator/info",
            "/error"
    ));

    public String resolveJwkSetUri() {
        if (StringUtils.hasText(jwkSetUri)) {
            return jwkSetUri.trim();
        }
        String normalizedIssuer = normalizeIssuerUri();
        return normalizedIssuer + "/.well-known/jwks.json";
    }

    public String normalizeIssuerUri() {
        if (!StringUtils.hasText(issuerUri)) {
            throw new IllegalStateException("La propiedad 'pedidos360.security.issuer-uri' (COGNITO_ISSUER_URI) es obligatoria.");
        }
        return issuerUri.trim().replaceAll("/+$", "");
    }

    public String getIssuerUri() {
        return issuerUri;
    }

    public void setIssuerUri(String issuerUri) {
        this.issuerUri = issuerUri;
    }

    public String getJwkSetUri() {
        return jwkSetUri;
    }

    public void setJwkSetUri(String jwkSetUri) {
        this.jwkSetUri = jwkSetUri;
    }

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public boolean isValidateClientId() {
        return validateClientId;
    }

    public void setValidateClientId(boolean validateClientId) {
        this.validateClientId = validateClientId;
    }

    public List<String> getAllowedTokenUses() {
        return allowedTokenUses;
    }

    public void setAllowedTokenUses(List<String> allowedTokenUses) {
        this.allowedTokenUses = allowedTokenUses;
    }

    public List<String> getAllowedOrigins() {
        return allowedOrigins;
    }

    public void setAllowedOrigins(List<String> allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
    }

    public List<String> getPublicPaths() {
        return publicPaths;
    }

    public void setPublicPaths(List<String> publicPaths) {
        this.publicPaths = publicPaths;
    }
}
