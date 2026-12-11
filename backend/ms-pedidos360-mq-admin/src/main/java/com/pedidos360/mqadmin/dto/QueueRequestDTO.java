package com.pedidos360.mqadmin.dto;

import jakarta.validation.constraints.NotBlank;

public record QueueRequestDTO(
        @NotBlank(message = "queueName es obligatorio.")
        String queueName,
        Boolean createDlq,
        String exchangeName,
        String dlxExchangeName,
        String routingKey
) {
}
