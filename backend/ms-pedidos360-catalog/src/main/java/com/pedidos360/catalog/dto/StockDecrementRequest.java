package com.pedidos360.catalog.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record StockDecrementRequest(
        @NotNull(message = "La cantidad a descontar es obligatoria.")
        @Min(value = 1, message = "La cantidad a descontar debe ser al menos 1.")
        Integer quantity
) {
}
