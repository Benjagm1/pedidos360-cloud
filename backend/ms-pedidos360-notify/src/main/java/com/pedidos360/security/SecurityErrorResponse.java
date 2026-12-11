package com.pedidos360.security;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Sobre de respuesta JSON estándar para errores de autenticación (401) y autorización (403),
 * alineado con el contrato ApiResponseDTO de Pedidos360.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SecurityErrorResponse(
        boolean ok,
        int statusCode,
        String message,
        Object data,
        long count
) {
    public static SecurityErrorResponse of(int statusCode, String message) {
        return new SecurityErrorResponse(false, statusCode, message, null, 0L);
    }
}
