package com.pedidos360.audit.config;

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
    public OpenAPI auditOpenAPI() {
        final String schemeName = "CognitoBearerJWT";
        return new OpenAPI()
                .info(new Info()
                        .title("Pedidos360 - Audit Service API")
                        .version("1.0.0")
                        .description("Auditoría inmutable de pedidos y trazabilidad consumida desde Kafka (orders.events y audit.timeline)."))
                .addSecurityItem(new SecurityRequirement().addList(schemeName))
                .components(new Components()
                        .addSecuritySchemes(schemeName, new SecurityScheme()
                                .name(schemeName)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("JWT emitido por Amazon Cognito (roles Admin o Auditor)")));
    }
}
