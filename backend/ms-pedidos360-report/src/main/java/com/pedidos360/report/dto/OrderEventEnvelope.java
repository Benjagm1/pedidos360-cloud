package com.pedidos360.report.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderEventEnvelope(
        String type,
        String eventId,
        Instant timestamp,
        String traceId,
        String correlationId,
        OrderEventData payload
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OrderEventData(
            Long orderId,
            String customerEmail,
            String previousStatus,
            String currentStatus,
            BigDecimal totalAmount,
            String notes,
            List<OrderItemData> items,
            Instant createdAt,
            Instant acceptedAt,
            Instant deliveredAt
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OrderItemData(
            Long id,
            Long productId,
            String productName,
            Integer quantity,
            BigDecimal unitPrice,
            BigDecimal subtotal
    ) {
    }
}
