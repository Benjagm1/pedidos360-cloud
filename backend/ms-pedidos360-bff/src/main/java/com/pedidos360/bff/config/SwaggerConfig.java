package com.pedidos360.bff.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI bffOpenAPI() {
        final String schemeName = "CognitoBearerJWT";
        return new OpenAPI()
                .info(new Info()
                        .title("Pedidos360 - BFF Edge Gateway API")
                        .version("1.0.0")
                        .description("Punto único de entrada detrás de AWS API Gateway con validación JWT Amazon Cognito y enrutamiento hacia los microservicios internos."))
                .addSecurityItem(new SecurityRequirement().addList(schemeName))
                .components(new Components()
                        .addSecuritySchemes(schemeName, new SecurityScheme()
                                .name(schemeName)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("JWT emitido por Amazon Cognito (Access Token o ID Token)")));
    }
}
