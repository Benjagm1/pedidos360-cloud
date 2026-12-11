package com.pedidos360.kafkaadmin.dto;

import jakarta.validation.constraints.Min;

public record KafkaTopicConfigUpdateDTO(
        @Min(value = 1, message = "El número de particiones debe ser al menos 1.")
        Integer partitions,

        Long retentionMs,

        String cleanupPolicy
) {
}
