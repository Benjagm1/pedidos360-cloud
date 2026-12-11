package com.pedidos360.orders.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record OrderCreateRequest(
        @NotBlank(message = "customerEmail es obligatorio.")
        @Email(message = "customerEmail debe ser un correo electrónico válido.")
        String customerEmail,

        @NotEmpty(message = "El pedido debe contener al menos un ítem.")
        @Valid
        List<OrderItemRequest> items,

        @Size(max = 500, message = "Las notas no pueden exceder 500 caracteres.")
        String notes
) {
}
