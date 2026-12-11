package com.pedidos360.mqadmin.dto;

import jakarta.validation.constraints.NotBlank;

public record RabbitBindingRequestDTO(
        @NotBlank(message = "exchangeName es obligatorio.")
        String exchangeName,

        @NotBlank(message = "queueName es obligatorio.")
        String queueName,

        @NotBlank(message = "routingKey es obligatorio.")
        String routingKey
) {
}
