package com.pedidos360.security;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Validador personalizado de claims específicos de Amazon Cognito:
 * - Verifica que el claim "token_use" sea válido ("access" o "id").
 * - Opcionalmente valida el App Client ID (claim "client_id" en Access Token o "aud" en ID Token).
 */
public class CognitoTokenValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error INVALID_TOKEN_USE = new OAuth2Error(
            "invalid_token",
            "El claim 'token_use' del JWT de Cognito no es válido o no está permitido.",
            null
    );

    private static final OAuth2Error INVALID_CLIENT_ID = new OAuth2Error(
            "invalid_token",
            "El JWT de Cognito no pertenece al App Client configurado para Pedidos360.",
            null
    );

    private final CognitoSecurityProperties properties;

    public CognitoTokenValidator(CognitoSecurityProperties properties) {
        this.properties = properties;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        String tokenUse = jwt.getClaimAsString("token_use");
        List<String> allowedUses = properties.getAllowedTokenUses();

        if (!StringUtils.hasText(tokenUse) || (allowedUses != null && !allowedUses.contains(tokenUse))) {
            return OAuth2TokenValidatorResult.failure(INVALID_TOKEN_USE);
        }

        if (properties.isValidateClientId() && StringUtils.hasText(properties.getClientId())) {
            String expectedClientId = properties.getClientId().trim();
            boolean clientMatches;

            if ("access".equals(tokenUse)) {
                String tokenClientId = jwt.getClaimAsString("client_id");
                clientMatches = expectedClientId.equals(tokenClientId);
            } else {
                List<String> audiences = jwt.getAudience();
                clientMatches = audiences != null && audiences.contains(expectedClientId);
            }

            if (!clientMatches) {
                return OAuth2TokenValidatorResult.failure(INVALID_CLIENT_ID);
            }
        }

        return OAuth2TokenValidatorResult.success();
    }
}
