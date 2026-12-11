package com.pedidos360.audit.model;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Registro inmutable de auditoría en pedidos_audit.
 * No expone operaciones de actualización ni borrado (append-only).
 */
@Entity
@Table(name = "audit_records", indexes = {
        @Index(name = "idx_audit_event_id", columnList = "event_id", unique = true),
        @Index(name = "idx_audit_order_id", columnList = "order_id"),
        @Index(name = "idx_audit_actor_email", columnList = "actor_email"),
        @Index(name = "idx_audit_action", columnList = "action"),
        @Index(name = "idx_audit_timestamp", columnList = "event_timestamp")
})
public class AuditRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, updatable = false, length = 120)
    private String eventId;

    @Column(name = "source_topic", nullable = false, updatable = false, length = 80)
    private String sourceTopic;

    @Column(name = "order_id", updatable = false)
    private Long orderId;

    @Column(name = "actor_email", updatable = false, length = 180)
    private String actorEmail;

    @Column(name = "action", nullable = false, updatable = false, length = 120)
    private String action;

    @Column(name = "previous_status", updatable = false, length = 40)
    private String previousStatus;

    @Column(name = "new_status", updatable = false, length = 40)
    private String newStatus;

    @Column(name = "source_ip", updatable = false, length = 64)
    private String sourceIp;

    @Column(name = "trace_id", updatable = false, length = 120)
    private String traceId;

    @Column(name = "correlation_id", updatable = false, length = 120)
    private String correlationId;

    @Column(name = "details", updatable = false, length = 1000)
    private String details;

    @Column(name = "event_timestamp", nullable = false, updatable = false)
    private Instant timestamp;

    public AuditRecord() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getSourceTopic() {
        return sourceTopic;
    }

    public void setSourceTopic(String sourceTopic) {
        this.sourceTopic = sourceTopic;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public String getActorEmail() {
        return actorEmail;
    }

    public void setActorEmail(String actorEmail) {
        this.actorEmail = actorEmail;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getPreviousStatus() {
        return previousStatus;
    }

    public void setPreviousStatus(String previousStatus) {
        this.previousStatus = previousStatus;
    }

    public String getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(String newStatus) {
        this.newStatus = newStatus;
    }

    public String getSourceIp() {
        return sourceIp;
    }

    public void setSourceIp(String sourceIp) {
        this.sourceIp = sourceIp;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
}
