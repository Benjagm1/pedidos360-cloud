package com.pedidos360.notify.dto;

import jakarta.validation.constraints.NotBlank;

public record TestCommandRequest(
        @NotBlank(message = "exchange es obligatorio (cmd.direct o cmd.topic).")
        String exchange,

        @NotBlank(message = "routingKey es obligatorio (ej. email.send, kitchen.ticket, invoice.gen, email.send.high).")
        String routingKey,

        @NotBlank(message = "message es obligatorio (incluir 'FALLA' para probar enrutamiento a DLQ).")
        String message,

        String eventId
) {
}
