package com.pedidos360.mqadmin.dto;

import java.util.Map;

public record RabbitQueueInfoDTO(
        String name,
        boolean durable,
        long messages,
        int consumers,
        String dlqName,
        String exchangeName,
        String routingKey,
        Map<String, Object> arguments
) {
}
