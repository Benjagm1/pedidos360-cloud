package com.pedidos360.bff.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(BffRoutingConfig.ServiceUrlsProperties.class)
public class BffRoutingConfig {

    @Bean
    public RestClient proxyRestClient() {
        return RestClient.builder().build();
    }

    @ConfigurationProperties(prefix = "pedidos360.bff.services")
    public record ServiceUrlsProperties(
            String ordersUrl,
            String catalogUrl,
            String notifyUrl,
            String reportUrl,
            String auditUrl,
            String mqAdminUrl,
            String kafkaAdminUrl
    ) {
    }
}
