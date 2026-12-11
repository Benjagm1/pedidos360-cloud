package com.pedidos360.audit.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pedidos360.audit.model.AuditRecord;
import com.pedidos360.audit.repository.AuditRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Consumidor Kafka de orders.events y audit.timeline que persiste registros inmutables en pedidos_audit.
 */
@Service
public class AuditKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(AuditKafkaConsumer.class);

    private final ObjectMapper objectMapper;
    private final AuditRecordRepository auditRecordRepository;

    public AuditKafkaConsumer(ObjectMapper objectMapper, AuditRecordRepository auditRecordRepository) {
        this.objectMapper = objectMapper;
        this.auditRecordRepository = auditRecordRepository;
    }

    @KafkaListener(
            topics = {
                    "${pedidos360.kafka.topics.orders-events:orders.events}",
                    "${pedidos360.kafka.topics.audit-timeline:audit.timeline}"
            },
            groupId = "${pedidos360.kafka.groups.audit:pedidos360-audit-group}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void onKafkaMessage(
            String rawMessage,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic
    ) throws Exception {
        JsonNode root = objectMapper.readTree(rawMessage);
        if (root == null || !root.isObject()) {
            throw new IllegalArgumentException("Mensaje Kafka inválido para auditoría en tópico '" + topic + "'");
        }

        String eventId = textOrNull(root, "eventId");
        if (eventId == null || eventId.isBlank()) {
            eventId = topic + "-" + UUID.randomUUID();
        }

        // Idempotencia estricta: no duplicar registros con el mismo eventId
        if (auditRecordRepository.existsByEventId(eventId)) {
            log.warn("[AUDIT-IDEMPOTENCY] Registro duplicado omitido eventId={} topic={}", eventId, topic);
            return;
        }

        JsonNode payload = root.has("payload") && root.get("payload").isObject() ? root.get("payload") : root;

        AuditRecord record = new AuditRecord();
        record.setEventId(eventId);
        record.setSourceTopic(topic);
        record.setTraceId(textOrNull(root, "traceId"));
        record.setCorrelationId(textOrNull(root, "correlationId"));

        Instant timestamp = parseInstant(textOrNull(root, "timestamp"));
        if (timestamp == null) {
            timestamp = parseInstant(textOrNull(payload, "when"));
        }
        record.setTimestamp(timestamp != null ? timestamp : Instant.now());

        if ("audit.timeline".equals(topic)) {
            record.setOrderId(parseLong(textOrNull(payload, "entityId")));
            record.setActorEmail(firstNonBlank(textOrNull(payload, "whoEmail"), textOrNull(payload, "who"), "system"));
            record.setAction(firstNonBlank(textOrNull(payload, "what"), textOrNull(root, "type"), "AUDIT_EVENT"));
            record.setPreviousStatus(textOrNull(payload, "previousState"));
            record.setNewStatus(textOrNull(payload, "newState"));
            record.setSourceIp(firstNonBlank(textOrNull(payload, "fromIp"), "internal"));
            record.setDetails(textOrNull(payload, "details"));
        } else {
            // orders.events
            record.setOrderId(payload.hasNonNull("orderId") ? payload.get("orderId").asLong() : null);
            record.setActorEmail(firstNonBlank(textOrNull(payload, "customerEmail"), "system"));
            record.setAction(firstNonBlank(textOrNull(root, "type"), "ORDER_EVENT"));
            record.setPreviousStatus(textOrNull(payload, "previousStatus"));
            record.setNewStatus(textOrNull(payload, "currentStatus"));
            record.setSourceIp("kafka:orders.events");
            record.setDetails("Evento de dominio " + record.getAction() + " para pedido #" + record.getOrderId());
        }

        auditRecordRepository.save(record);
        log.info("[AUDIT-SAVED] eventId={} topic={} orderId={} actor='{}' action='{}' {} -> {}",
                record.getEventId(), topic, record.getOrderId(), record.getActorEmail(),
                record.getAction(), record.getPreviousStatus(), record.getNewStatus());
    }

    private String textOrNull(JsonNode node, String field) {
        return node != null && node.hasNonNull(field) ? node.get(field).asText() : null;
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Instant parseInstant(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(value.trim());
        } catch (Exception ex) {
            return null;
        }
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return null;
    }
}
