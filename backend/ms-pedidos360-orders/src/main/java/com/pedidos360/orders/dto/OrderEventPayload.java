package com.pedidos360.orders.dto;

import com.pedidos360.orders.model.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderEventPayload(
        Long orderId,
        String customerEmail,
        OrderStatus previousStatus,
        OrderStatus currentStatus,
        BigDecimal totalAmount,
        String notes,
        List<OrderResponse.OrderItemResponse> items,
        Instant createdAt,
        Instant acceptedAt,
        Instant deliveredAt
) {
}
