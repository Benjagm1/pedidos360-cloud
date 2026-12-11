package com.pedidos360.orders.dto;

import com.pedidos360.orders.model.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OrderStatusUpdateRequest(
        @NotNull(message = "El campo 'status' es obligatorio.")
        OrderStatus status,

        @Size(max = 500, message = "Las notas no pueden exceder 500 caracteres.")
        String notes
) {
}
