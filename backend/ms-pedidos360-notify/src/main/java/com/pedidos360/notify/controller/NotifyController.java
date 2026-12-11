package com.pedidos360.notify.controller;

import com.pedidos360.notify.dto.ApiResponseDTO;
import com.pedidos360.notify.dto.DeadLetterRecord;
import com.pedidos360.notify.dto.ProcessedNotificationRecord;
import com.pedidos360.notify.dto.TestCommandRequest;
import com.pedidos360.notify.service.NotificationStoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/notify")
@Tag(name = "Notificaciones RabbitMQ", description = "Observabilidad en memoria de notificaciones procesadas, DLQ y envío de mensajes de prueba")
public class NotifyController {

    private final NotificationStoreService storeService;
    private final RabbitTemplate rabbitTemplate;

    public NotifyController(NotificationStoreService storeService, RabbitTemplate rabbitTemplate) {
        this.storeService = storeService;
        this.rabbitTemplate = rabbitTemplate;
    }

    @GetMapping("/processed")
    @PreAuthorize("hasAnyRole('Admin', 'Operator', 'Auditor')")
    @Operation(summary = "Listar notificaciones procesadas", description = "Consulta el caché de idempotencia en memoria de mensajes confirmados con basicAck")
    public ResponseEntity<ApiResponseDTO<List<ProcessedNotificationRecord>>> listProcessed() {
        List<ProcessedNotificationRecord> records = storeService.getProcessedRecords();
        return ResponseEntity.ok(ApiResponseDTO.ok(
                HttpStatus.OK.value(),
                "Notificaciones procesadas obtenidas exitosamente.",
                records,
                records.size()
        ));
    }

    @GetMapping("/dead-letters")
    @PreAuthorize("hasAnyRole('Admin', 'Operator', 'Auditor')")
    @Operation(summary = "Listar mensajes enviados a DLQ", description = "Muestra el historial en memoria de mensajes rechazados con basicNack hacia cmd.dead.dlx")
    public ResponseEntity<ApiResponseDTO<List<DeadLetterRecord>>> listDeadLetters() {
        List<DeadLetterRecord> records = storeService.getDeadLetterRecords();
        return ResponseEntity.ok(ApiResponseDTO.ok(
                HttpStatus.OK.value(),
                "Registro de mensajes muertos (DLQ) obtenido exitosamente.",
                records,
                records.size()
        ));
    }

    @PostMapping("/test")
    @PreAuthorize("hasAnyRole('Admin', 'Operator')")
    @Operation(summary = "Enviar comando de prueba a RabbitMQ", description = "Publica un mensaje hacia cmd.direct o cmd.topic; incluir 'FALLA' para verificar el enrutamiento automático a .dlq")
    public ResponseEntity<ApiResponseDTO<Map<String, Object>>> sendTestCommand(
            @Valid @RequestBody TestCommandRequest request
    ) {
        String eventId = request.eventId() != null && !request.eventId().isBlank()
                ? request.eventId().trim()
                : UUID.randomUUID().toString();

        Map<String, Object> envelope = Map.of(
                "type", "TestCommand",
                "eventId", eventId,
                "timestamp", Instant.now().toString(),
                "traceId", UUID.randomUUID().toString(),
                "correlationId", "test-" + eventId,
                "payload", Map.of("message", request.message())
        );

        rabbitTemplate.convertAndSend(request.exchange(), request.routingKey(), envelope);

        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiResponseDTO.ok(
                        HttpStatus.ACCEPTED.value(),
                        "Comando de prueba publicado en exchange='" + request.exchange() + "' routingKey='" + request.routingKey() + "'.",
                        envelope,
                        1L
                ));
    }
}
