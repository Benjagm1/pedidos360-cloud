package com.pedidos360.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.util.StringUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Configuración base de seguridad OAuth2 Resource Server (JWT RS256) para Amazon Cognito.
 * - Lee spring.security.oauth2.resourceserver.jwt.issuer-uri (${COGNITO_ISSUER_URI}).
 * - Valida firma RS256 contra JWKS de Amazon Cognito, más issuer, exp, nbf y token_use.
 * - Mapea cognito:groups a ROLE_Admin, ROLE_Operator, ROLE_Customer, ROLE_Auditor.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(CognitoSecurityProperties.class)
public class SecurityConfig {

    @Bean
    public JwtDecoder jwtDecoder(
            CognitoSecurityProperties properties,
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri:}") String springIssuerUri
    ) {
        String effectiveIssuer = StringUtils.hasText(springIssuerUri)
                ? springIssuerUri.trim().replaceAll("/+$", "")
                : properties.normalizeIssuerUri();

        String jwkSetUri = StringUtils.hasText(properties.getJwkSetUri())
                ? properties.getJwkSetUri().trim()
                : effectiveIssuer + "/.well-known/jwks.json";

        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri)
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();

        OAuth2TokenValidator<Jwt> defaultWithIssuer = JwtValidators.createDefaultWithIssuer(effectiveIssuer);
        OAuth2TokenValidator<Jwt> cognitoValidator = new CognitoTokenValidator(properties);
        jwtDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(defaultWithIssuer, cognitoValidator));

        return jwtDecoder;
    }

    @Bean
    public CognitoJwtAuthenticationConverter cognitoJwtAuthenticationConverter() {
        return new CognitoJwtAuthenticationConverter();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtDecoder jwtDecoder,
            CognitoJwtAuthenticationConverter jwtAuthenticationConverter,
            CognitoSecurityProperties properties,
            ObjectMapper objectMapper
    ) throws Exception {

        AuthenticationEntryPoint unauthorizedEntryPoint = (request, response, authException) -> {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            SecurityErrorResponse body = SecurityErrorResponse.of(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "No autorizado. Debes enviar un token JWT válido de Amazon Cognito en Authorization: Bearer <token>."
            );
            response.getWriter().write(objectMapper.writeValueAsString(body));
        };

        AccessDeniedHandler forbiddenHandler = (request, response, accessDeniedException) -> {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            SecurityErrorResponse body = SecurityErrorResponse.of(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Acceso denegado. Tu grupo de Amazon Cognito no cuenta con permisos suficientes para esta operación."
            );
            response.getWriter().write(objectMapper.writeValueAsString(body));
        };

        String[] publicPaths = properties.getPublicPaths().toArray(String[]::new);

        http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(unauthorizedEntryPoint)
                        .accessDeniedHandler(forbiddenHandler)
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(publicPaths).permitAll()
                        .requestMatchers("/api/admin/**").hasAnyRole("Admin", "ADMIN")
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint(unauthorizedEntryPoint)
                        .accessDeniedHandler(forbiddenHandler)
                        .jwt(jwt -> jwt
                                .decoder(jwtDecoder)
                                .jwtAuthenticationConverter(jwtAuthenticationConverter)
                        )
                );

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(CognitoSecurityProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(properties.getAllowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of(
                "Authorization", "Content-Type", "Accept", "Origin",
                "X-Requested-With", "X-Correlation-Id", "X-Trace-Id"
        ));
        configuration.setExposedHeaders(List.of("Authorization", "X-Correlation-Id", "X-Trace-Id"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
