package com.pedidos360.mqadmin.dto;

public record RabbitBindingInfoDTO(
        String sourceExchange,
        String destinationQueue,
        String routingKey
) {
}
