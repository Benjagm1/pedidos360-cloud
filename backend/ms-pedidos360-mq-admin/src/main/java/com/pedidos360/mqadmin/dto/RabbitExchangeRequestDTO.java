package com.pedidos360.mqadmin.dto;

import jakarta.validation.constraints.NotBlank;

public record RabbitExchangeRequestDTO(
        @NotBlank(message = "name es obligatorio.")
        String name,

        @NotBlank(message = "type es obligatorio (direct o topic).")
        String type,

        Boolean durable
) {
}
