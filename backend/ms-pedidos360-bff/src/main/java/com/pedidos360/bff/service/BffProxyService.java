package com.pedidos360.bff.service;

import com.pedidos360.security.JwtUserContext;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Reenvía solicitudes HTTP hacia los microservicios internos de Pedidos360,
 * propagando Authorization: Bearer <jwt>, X-Trace-Id, X-Correlation-Id y X-Forwarded-For.
 */
@Service
public class BffProxyService {

    private static final Logger log = LoggerFactory.getLogger(BffProxyService.class);

    private final RestClient proxyRestClient;

    public BffProxyService(RestClient proxyRestClient) {
        this.proxyRestClient = proxyRestClient;
    }

    public ResponseEntity<byte[]> forward(
            String targetBaseUrl,
            HttpServletRequest incomingRequest,
            byte[] requestBody
    ) {
        String path = incomingRequest.getRequestURI();
        String query = incomingRequest.getQueryString();
        String normalizedBase = targetBaseUrl.replaceAll("/+$", "");
        String targetUrl = normalizedBase + path + (query != null && !query.isBlank() ? "?" + query : "");

        HttpMethod method = HttpMethod.valueOf(incomingRequest.getMethod());
        String traceId = headerOrDefault(incomingRequest, "X-Trace-Id", UUID.randomUUID().toString());
        String correlationId = headerOrDefault(incomingRequest, "X-Correlation-Id", traceId);
        String forwardedFor = resolveForwardedFor(incomingRequest);

        log.debug("[BFF-PROXY] {} {} -> {}", method, path, targetUrl);

        try {
            RestClient.RequestBodySpec requestSpec = proxyRestClient
                    .method(method)
                    .uri(URI.create(targetUrl))
                    .header("X-Trace-Id", traceId)
                    .header("X-Correlation-Id", correlationId)
                    .header("X-Forwarded-For", forwardedFor);

            // Propagar el token Bearer JWT de Amazon Cognito (desde SecurityContext o header original)
            String bearerHeader = JwtUserContext.getBearerAuthorizationHeader()
                    .orElseGet(() -> incomingRequest.getHeader(HttpHeaders.AUTHORIZATION));
            if (bearerHeader != null && !bearerHeader.isBlank()) {
                requestSpec.header(HttpHeaders.AUTHORIZATION, bearerHeader);
            }

            String contentType = incomingRequest.getContentType();
            if (contentType != null && !contentType.isBlank()) {
                requestSpec.header(HttpHeaders.CONTENT_TYPE, contentType);
            }

            String accept = incomingRequest.getHeader(HttpHeaders.ACCEPT);
            if (accept != null && !accept.isBlank()) {
                requestSpec.header(HttpHeaders.ACCEPT, accept);
            }

            if (requestBody != null && requestBody.length > 0
                    && (method == HttpMethod.POST || method == HttpMethod.PUT || method == HttpMethod.PATCH || method == HttpMethod.DELETE)) {
                requestSpec.body(requestBody);
            }

            return requestSpec.exchange((clientRequest, clientResponse) -> {
                byte[] responseBytes = StreamUtils.copyToByteArray(clientResponse.getBody());
                HttpHeaders responseHeaders = new HttpHeaders();
                MediaType respContentType = clientResponse.getHeaders().getContentType();
                responseHeaders.setContentType(respContentType != null ? respContentType : MediaType.APPLICATION_JSON);
                responseHeaders.set("X-Trace-Id", traceId);
                responseHeaders.set("X-Correlation-Id", correlationId);

                return ResponseEntity
                        .status(clientResponse.getStatusCode())
                        .headers(responseHeaders)
                        .body(responseBytes);
            });
        } catch (Exception ex) {
            log.error("[BFF-PROXY] Error comunicando con upstream '{}': {}", targetUrl, ex.getMessage());
            String errorJson = """
                    {"ok":false,"statusCode":502,"message":"Error de comunicación desde BFF hacia servicio interno (%s).","count":0}
                    """.formatted(ex.getMessage() != null ? ex.getMessage().replace("\"", "'") : "upstream unreachable");

            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Trace-Id", traceId)
                    .body(errorJson.getBytes(StandardCharsets.UTF_8));
        }
    }

    private String headerOrDefault(HttpServletRequest request, String headerName, String fallback) {
        String value = request.getHeader(headerName);
        return value != null && !value.isBlank() ? value.trim() : fallback;
    }

    private String resolveForwardedFor(HttpServletRequest request) {
        String existing = request.getHeader("X-Forwarded-For");
        String remote = request.getRemoteAddr();
        if (existing != null && !existing.isBlank()) {
            return existing + ", " + remote;
        }
        return remote != null ? remote : "127.0.0.1";
    }
}
