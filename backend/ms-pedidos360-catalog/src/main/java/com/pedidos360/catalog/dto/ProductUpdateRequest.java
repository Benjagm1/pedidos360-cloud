package com.pedidos360.catalog.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductUpdateRequest(
        @Size(max = 150, message = "El nombre no puede exceder los 150 caracteres.")
        String name,

        @Size(max = 500, message = "La descripción no puede exceder los 500 caracteres.")
        String description,

        @DecimalMin(value = "0.01", message = "El precio debe ser mayor a 0.")
        BigDecimal price,

        @Min(value = 0, message = "El stock no puede ser negativo.")
        Integer stock,

        Boolean active
) {
}
