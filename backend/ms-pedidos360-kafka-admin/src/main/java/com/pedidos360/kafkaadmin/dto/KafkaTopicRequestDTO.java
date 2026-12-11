package com.pedidos360.kafkaadmin.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record KafkaTopicRequestDTO(
        @NotBlank(message = "El nombre del tópico es obligatorio.")
        String name,

        @Min(value = 1, message = "El número de particiones debe ser al menos 1.")
        Integer partitions,

        @Min(value = 1, message = "El factor de replicación debe ser al menos 1.")
        Short replicationFactor,

        Long retentionMs,

        String cleanupPolicy
) {
}
