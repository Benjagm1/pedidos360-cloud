package com.pedidos360.notify.dto;

import java.time.Instant;

public record DeadLetterRecord(
        String eventId,
        String type,
        String sourceQueue,
        String targetDlq,
        String exchange,
        String routingKey,
        String traceId,
        String correlationId,
        String reason,
        String rawPayload,
        Instant rejectedAt
) {
}
