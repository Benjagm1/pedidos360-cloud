package com.pedidos360.notify.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;

/**
 * Sobre común esperado en los comandos recibidos desde RabbitMQ.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CommandEnvelope(
        String type,
        String eventId,
        Instant timestamp,
        String traceId,
        String correlationId,
        JsonNode payload
) {
}
