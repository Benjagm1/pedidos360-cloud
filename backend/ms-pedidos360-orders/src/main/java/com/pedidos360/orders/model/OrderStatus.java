package com.pedidos360.orders.model;

import com.fasterxml.jackson.annotation.JsonCreator;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

/**
 * Máquina de estados estricta de Pedidos360:
 * CREADO -> ACEPTADO -> EN_PREPARACIÓN -> DESPACHADO -> ENTREGADO (o CANCELADO).
 * Prohibido pasar a DESPACHADO sin haber pasado previamente por ACEPTADO.
 */
public enum OrderStatus {

    CREADO("OrderCreated"),
    ACEPTADO("OrderAccepted"),
    EN_PREPARACION("OrderPreparing"),
    DESPACHADO("OrderDispatched"),
    ENTREGADO("OrderDelivered"),
    CANCELADO("OrderCancelled");

    private final String kafkaEventType;

    OrderStatus(String kafkaEventType) {
        this.kafkaEventType = kafkaEventType;
    }

    public String getKafkaEventType() {
        return kafkaEventType;
    }

    public Set<OrderStatus> allowedNextStatuses() {
        return switch (this) {
            case CREADO -> Set.of(ACEPTADO, CANCELADO);
            case ACEPTADO -> Set.of(EN_PREPARACION, CANCELADO);
            case EN_PREPARACION -> Set.of(DESPACHADO, CANCELADO);
            case DESPACHADO -> Set.of(ENTREGADO);
            case ENTREGADO, CANCELADO -> Set.of();
        };
    }

    public boolean canTransitionTo(OrderStatus target) {
        return target != null && allowedNextStatuses().contains(target);
    }

    /**
     * Acepta tanto "EN_PREPARACION" como "EN_PREPARACIÓN" (con o sin tilde / espacios).
     */
    @JsonCreator
    public static OrderStatus fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("El estado del pedido no puede estar vacío.");
        }
        String normalized = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('-', '_')
                .replace(' ', '_')
                .toUpperCase(Locale.ROOT);
        try {
            return OrderStatus.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    "Estado inválido '" + raw + "'. Estados válidos: CREADO, ACEPTADO, EN_PREPARACIÓN, DESPACHADO, ENTREGADO, CANCELADO.");
        }
    }
}
