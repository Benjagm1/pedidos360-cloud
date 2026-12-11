package com.pedidos360.audit.dto;

import com.pedidos360.audit.model.AuditRecord;

import java.time.Instant;

public record AuditRecordDTO(
        Long id,
        String eventId,
        String sourceTopic,
        Long orderId,
        String actorEmail,
        String action,
        String previousStatus,
        String newStatus,
        String sourceIp,
        String traceId,
        String correlationId,
        String details,
        Instant timestamp
) {
    public static AuditRecordDTO from(AuditRecord record) {
        return new AuditRecordDTO(
                record.getId(),
                record.getEventId(),
                record.getSourceTopic(),
                record.getOrderId(),
                record.getActorEmail(),
                record.getAction(),
                record.getPreviousStatus(),
                record.getNewStatus(),
                record.getSourceIp(),
                record.getTraceId(),
                record.getCorrelationId(),
                record.getDetails(),
                record.getTimestamp()
        );
    }
}
