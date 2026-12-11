package com.pedidos360.orders.dto;

import java.math.BigDecimal;

/**
 * Payload de comandos enviados vía RabbitMQ hacia cmd.direct y cmd.topic.
 */
public record CommandMessagePayload(
        Long orderId,
        String customerEmail,
        String status,
        String channel,
        String priority,
        BigDecimal totalAmount,
        String summary,
        String notes
) {
}
