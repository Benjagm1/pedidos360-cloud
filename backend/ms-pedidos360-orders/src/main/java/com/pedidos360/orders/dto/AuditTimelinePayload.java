package com.pedidos360.orders.dto;

import java.time.Instant;
import java.util.Set;

/**
 * Payload de auditoría para el tópico Kafka audit.timeline (quién / qué / cuándo / desde dónde).
 */
public record AuditTimelinePayload(
        String who,
        String whoEmail,
        Set<String> whoRoles,
        String what,
        String entityType,
        String entityId,
        String previousState,
        String newState,
        String details,
        Instant when,
        String fromService,
        String fromIp,
        String fromEndpoint
) {
}
