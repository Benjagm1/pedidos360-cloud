package com.pedidos360.kafkaadmin.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponseDTO<T>(
        boolean ok,
        int statusCode,
        String message,
        T data,
        long count
) {
    public static <T> ApiResponseDTO<T> ok(int statusCode, String message, T data, long count) {
        return new ApiResponseDTO<>(true, statusCode, message, data, count);
    }

    public static <T> ApiResponseDTO<T> error(int statusCode, String message) {
        return new ApiResponseDTO<>(false, statusCode, message, null, 0L);
    }
}
