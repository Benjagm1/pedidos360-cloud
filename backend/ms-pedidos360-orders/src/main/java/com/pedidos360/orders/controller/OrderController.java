package com.pedidos360.orders.controller;

import com.pedidos360.orders.dto.ApiResponseDTO;
import com.pedidos360.orders.dto.OrderCreateRequest;
import com.pedidos360.orders.dto.OrderResponse;
import com.pedidos360.orders.dto.OrderStatusUpdateRequest;
import com.pedidos360.orders.model.OrderStatus;
import com.pedidos360.orders.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Pedidos y Despachos", description = "Ciclo de vida de pedidos, integración con catálogo, comandos RabbitMQ y eventos/auditoría Kafka")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('Admin', 'Operator', 'Customer')")
    @Operation(summary = "Crear pedido", description = "Crea un nuevo pedido en estado CREADO y publica comandos/eventos")
    public ResponseEntity<ApiResponseDTO<OrderResponse>> createOrder(
            @Valid @RequestBody OrderCreateRequest request,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            HttpServletRequest httpRequest
    ) {
        OrderResponse created = orderService.createOrder(
                request, traceId, correlationId, resolveClientIp(httpRequest), "POST /api/orders"
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDTO.ok(
                        HttpStatus.CREATED.value(),
                        "Pedido creado en estado CREADO exitosamente.",
                        created,
                        1L
                ));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('Admin', 'Operator', 'Customer', 'Auditor')")
    @Operation(summary = "Obtener pedido por ID", description = "Retorna el detalle completo e ítems del pedido")
    public ResponseEntity<ApiResponseDTO<OrderResponse>> getOrderById(@PathVariable Long id) {
        OrderResponse order = orderService.getOrderById(id);
        return ResponseEntity.ok(ApiResponseDTO.ok(
                HttpStatus.OK.value(),
                "Pedido obtenido exitosamente.",
                order,
                1L
        ));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('Admin', 'Operator')")
    @Operation(summary = "Actualizar estado de pedido", description = "Avanza el pedido siguiendo CREADO -> ACEPTADO -> EN_PREPARACIÓN -> DESPACHADO -> ENTREGADO (o CANCELADO)")
    public ResponseEntity<ApiResponseDTO<OrderResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody OrderStatusUpdateRequest request,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            HttpServletRequest httpRequest
    ) {
        OrderResponse updated = orderService.updateOrderStatus(
                id, request, traceId, correlationId, resolveClientIp(httpRequest), "PUT /api/orders/" + id + "/status"
        );
        return ResponseEntity.ok(ApiResponseDTO.ok(
                HttpStatus.OK.value(),
                "Estado del pedido actualizado a " + updated.status() + " exitosamente.",
                updated,
                1L
        ));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('Admin', 'Operator', 'Customer', 'Auditor')")
    @Operation(summary = "Listar y filtrar pedidos", description = "Filtra pedidos opcionalmente por status, from y to (ISO-8601 o YYYY-MM-DD)")
    public ResponseEntity<ApiResponseDTO<List<OrderResponse>>> listOrders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to
    ) {
        OrderStatus parsedStatus = status != null && !status.isBlank() ? OrderStatus.fromValue(status) : null;
        Instant fromInstant = parseDateTime(from, true);
        Instant toInstant = parseDateTime(to, false);

        List<OrderResponse> orders = orderService.searchOrders(parsedStatus, fromInstant, toInstant);
        return ResponseEntity.ok(ApiResponseDTO.ok(
                HttpStatus.OK.value(),
                "Pedidos obtenidos exitosamente.",
                orders,
                orders.size()
        ));
    }

    private Instant parseDateTime(String value, boolean startOfDay) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return Instant.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            try {
                LocalDate date = LocalDate.parse(trimmed);
                return startOfDay
                        ? date.atStartOfDay(ZoneOffset.UTC).toInstant()
                        : date.plusDays(1).atStartOfDay(ZoneOffset.UTC).minusNanos(1).toInstant();
            } catch (DateTimeParseException ex) {
                throw new IllegalArgumentException(
                        "Formato de fecha inválido '" + value + "'. Usa ISO-8601 (2026-12-10T00:00:00Z) o YYYY-MM-DD.");
            }
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
