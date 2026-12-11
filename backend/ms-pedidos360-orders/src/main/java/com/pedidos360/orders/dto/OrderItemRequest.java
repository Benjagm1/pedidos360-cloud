package com.pedidos360.orders.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record OrderItemRequest(
        @NotNull(message = "productId es obligatorio.")
        Long productId,

        @NotBlank(message = "productName es obligatorio.")
        String productName,

        @NotNull(message = "quantity es obligatoria.")
        @Min(value = 1, message = "La cantidad debe ser al menos 1.")
        Integer quantity,

        @NotNull(message = "unitPrice es obligatorio.")
        @DecimalMin(value = "0.01", message = "El precio unitario debe ser mayor a 0.")
        BigDecimal unitPrice
) {
}
