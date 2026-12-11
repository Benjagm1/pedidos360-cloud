package com.pedidos360.orders.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Sobre común de eventos y comandos para RabbitMQ y Apache Kafka en Pedidos360.
 */
public record EventEnvelope<T>(
        String type,
        String eventId,
        Instant timestamp,
        String traceId,
        String correlationId,
        T payload
) {
    public static <T> EventEnvelope<T> of(String type, String traceId, String correlationId, T payload) {
        return new EventEnvelope<>(
                type,
                UUID.randomUUID().toString(),
                Instant.now(),
                traceId != null && !traceId.isBlank() ? traceId : UUID.randomUUID().toString(),
                correlationId != null && !correlationId.isBlank() ? correlationId : UUID.randomUUID().toString(),
                payload
        );
    }
}
