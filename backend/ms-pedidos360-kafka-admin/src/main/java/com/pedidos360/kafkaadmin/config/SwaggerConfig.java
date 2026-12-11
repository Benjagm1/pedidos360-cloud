package com.pedidos360.kafkaadmin.config;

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
    public OpenAPI kafkaAdminOpenAPI() {
        final String schemeName = "CognitoBearerJWT";
        return new OpenAPI()
                .info(new Info()
                        .title("Pedidos360 - Kafka Admin Service API")
                        .version("1.0.0")
                        .description("Administración programática de tópicos, particiones, retención y Consumer Groups en Apache Kafka mediante AdminClient."))
                .addSecurityItem(new SecurityRequirement().addList(schemeName))
                .components(new Components()
                        .addSecuritySchemes(schemeName, new SecurityScheme()
                                .name(schemeName)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("JWT emitido por Amazon Cognito (requiere rol Admin)")));
    }
}
