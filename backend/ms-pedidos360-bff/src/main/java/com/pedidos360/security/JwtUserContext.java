package com.pedidos360.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Utilidad estática para acceder al usuario autenticado de Amazon Cognito
 * y propagar el token Bearer JWT desde el BFF hacia los microservicios internos.
 */
public final class JwtUserContext {

    private JwtUserContext() {
    }

    public static Optional<Jwt> getCurrentJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            return Optional.of(jwtAuth.getToken());
        }
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return Optional.of(jwt);
        }
        return Optional.empty();
    }

    public static Optional<String> getSubject() {
        return getCurrentJwt().map(Jwt::getSubject);
    }

    public static Optional<String> getUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()) {
            return Optional.ofNullable(authentication.getName());
        }
        return Optional.empty();
    }

    public static Optional<String> getEmail() {
        return getCurrentJwt().map(jwt -> jwt.getClaimAsString("email"));
    }

    public static Set<String> getRoles() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return Collections.emptySet();
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(auth -> auth.startsWith("ROLE_"))
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Retorna el encabezado completo "Bearer <jwt>" listo para reenviar en llamadas internas BFF -> MS.
     */
    public static Optional<String> getBearerAuthorizationHeader() {
        return getCurrentJwt().map(jwt -> "Bearer " + jwt.getTokenValue());
    }
}
