package com.pedidos360.mqadmin.dto;

public record RabbitExchangeInfoDTO(
        String name,
        String type,
        boolean durable
) {
}
