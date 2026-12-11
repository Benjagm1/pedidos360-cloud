package com.pedidos360.notify.dto;

import java.time.Instant;

public record ProcessedNotificationRecord(
        String eventId,
        String type,
        String queue,
        String exchange,
        String routingKey,
        String traceId,
        String correlationId,
        String rawPayload,
        Instant processedAt
) {
}
