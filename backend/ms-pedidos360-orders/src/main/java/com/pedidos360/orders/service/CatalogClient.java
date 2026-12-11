package com.pedidos360.orders.service;

import com.pedidos360.orders.exception.CatalogIntegrationException;
import com.pedidos360.security.JwtUserContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

/**
 * Cliente HTTP hacia ms-pedidos360-catalog para descontar stock al aceptar un pedido.
 * Propaga el token JWT Bearer de Amazon Cognito junto con X-Trace-Id y X-Correlation-Id.
 */
@Component
public class CatalogClient {

    private static final Logger log = LoggerFactory.getLogger(CatalogClient.class);

    private final RestClient catalogRestClient;

    public CatalogClient(RestClient catalogRestClient) {
        this.catalogRestClient = catalogRestClient;
    }

    public void decrementStock(Long productId, Integer quantity, String traceId, String correlationId) {
        try {
            RestClient.RequestBodySpec request = catalogRestClient.put()
                    .uri("/api/catalog/products/{id}/decrement", productId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Trace-Id", traceId)
                    .header("X-Correlation-Id", correlationId);

            JwtUserContext.getBearerAuthorizationHeader()
                    .ifPresent(bearer -> request.header(HttpHeaders.AUTHORIZATION, bearer));

            request.body(Map.of("quantity", quantity))
                    .retrieve()
                    .toBodilessEntity();

            log.info("Stock descontado en ms-pedidos360-catalog para productId={} quantity={} correlationId={}",
                    productId, quantity, correlationId);
        } catch (RestClientResponseException ex) {
            log.error("Error al descontar stock en catálogo productId={} status={} body={}",
                    productId, ex.getStatusCode().value(), ex.getResponseBodyAsString());
            throw new CatalogIntegrationException(
                    "No fue posible descontar stock del producto id=" + productId + " en catálogo: "
                            + ex.getResponseBodyAsString(),
                    ex.getStatusCode().value()
            );
        } catch (Exception ex) {
            log.error("Fallo de comunicación con ms-pedidos360-catalog para productId={}: {}", productId, ex.getMessage());
            throw new CatalogIntegrationException(
                    "Error de comunicación con ms-pedidos360-catalog al descontar producto id=" + productId + ": " + ex.getMessage(),
                    502
            );
        }
    }
}
