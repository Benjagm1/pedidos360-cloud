package com.pedidos360.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Convierte un JWT emitido por Amazon Cognito en un {@link JwtAuthenticationToken} de Spring Security:
 * - Mapea el claim "cognito:groups" preservando el nombre del grupo con prefijo ROLE_:
 *   Admin -> ROLE_Admin, Operator -> ROLE_Operator, Customer -> ROLE_Customer, Auditor -> ROLE_Auditor.
 * - Mapea los claims "scope" / "scp" -> authorities "SCOPE_<scope>".
 * - Resuelve el principal priorizando "cognito:username", "username", "email" y finalmente "sub".
 */
public class CognitoJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final String COGNITO_GROUPS_CLAIM = "cognito:groups";
    private static final String ROLE_PREFIX = "ROLE_";
    private static final String SCOPE_PREFIX = "SCOPE_";

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>();

        extractCognitoGroups(jwt, authorities);
        extractScopes(jwt, authorities);

        String principalName = resolvePrincipalName(jwt);
        return new JwtAuthenticationToken(jwt, authorities, principalName);
    }

    private void extractCognitoGroups(Jwt jwt, Set<GrantedAuthority> authorities) {
        Object groupsClaim = jwt.getClaims().get(COGNITO_GROUPS_CLAIM);
        if (groupsClaim instanceof Collection<?> groups) {
            for (Object item : groups) {
                if (item != null) {
                    String rawGroup = item.toString().trim();
                    if (!rawGroup.isEmpty()) {
                        String authority = rawGroup.startsWith(ROLE_PREFIX) ? rawGroup : ROLE_PREFIX + rawGroup;
                        authorities.add(new SimpleGrantedAuthority(authority));
                    }
                }
            }
        }
    }

    private void extractScopes(Jwt jwt, Set<GrantedAuthority> authorities) {
        String scopeClaim = jwt.getClaimAsString("scope");
        if (StringUtils.hasText(scopeClaim)) {
            for (String scope : scopeClaim.trim().split("\\s+")) {
                if (StringUtils.hasText(scope)) {
                    authorities.add(new SimpleGrantedAuthority(SCOPE_PREFIX + scope));
                }
            }
        }

        List<String> scpClaim = jwt.getClaimAsStringList("scp");
        if (scpClaim != null) {
            for (String scope : scpClaim) {
                if (StringUtils.hasText(scope)) {
                    authorities.add(new SimpleGrantedAuthority(SCOPE_PREFIX + scope.trim()));
                }
            }
        }
    }

    private String resolvePrincipalName(Jwt jwt) {
        for (String claim : List.of("cognito:username", "username", "email")) {
            String value = jwt.getClaimAsString(claim);
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return jwt.getSubject();
    }
}
