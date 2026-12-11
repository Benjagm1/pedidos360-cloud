package com.pedidos360.mqadmin.controller;

import com.pedidos360.mqadmin.dto.ApiResponseDTO;
import com.pedidos360.mqadmin.dto.QueueRequestDTO;
import com.pedidos360.mqadmin.dto.RabbitBindingInfoDTO;
import com.pedidos360.mqadmin.dto.RabbitBindingRequestDTO;
import com.pedidos360.mqadmin.dto.RabbitExchangeInfoDTO;
import com.pedidos360.mqadmin.dto.RabbitExchangeRequestDTO;
import com.pedidos360.mqadmin.dto.RabbitQueueInfoDTO;
import com.pedidos360.mqadmin.service.RabbitAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/mq")
@PreAuthorize("hasRole('Admin')")
@Tag(name = "RabbitMQ Admin", description = "Gestión programática de colas, DLQs, exchanges y bindings vía AmqpAdmin (requiere rol Admin)")
public class MqAdminController {

    private final RabbitAdminService adminService;

    public MqAdminController(RabbitAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/queues")
    @Operation(summary = "Listar colas RabbitMQ", description = "Lista todas las colas del clúster con conteo de mensajes, consumidores y configuración DLQ")
    public ResponseEntity<ApiResponseDTO<List<RabbitQueueInfoDTO>>> listQueues() {
        try {
            List<RabbitQueueInfoDTO> queues = adminService.listQueues();
            return ResponseEntity.ok(ApiResponseDTO.ok(
                    HttpStatus.OK.value(),
                    "Colas RabbitMQ obtenidas exitosamente.",
                    queues,
                    queues.size()
            ));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponseDTO.error(HttpStatus.SERVICE_UNAVAILABLE.value(),
                            "Error al listar colas RabbitMQ: " + ex.getMessage()));
        }
    }

    @PostMapping("/queues")
    @Operation(summary = "Crear cola RabbitMQ (y DLQ opcional)", description = "Declara una cola durable y opcionalmente su DLQ vinculada mediante AmqpAdmin")
    public ResponseEntity<ApiResponseDTO<RabbitQueueInfoDTO>> createQueue(@Valid @RequestBody QueueRequestDTO request) {
        try {
            RabbitQueueInfoDTO created = adminService.createQueue(request);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponseDTO.ok(
                            HttpStatus.CREATED.value(),
                            "Cola '" + created.name() + "' creada exitosamente.",
                            created,
                            1L
                    ));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponseDTO.error(HttpStatus.BAD_REQUEST.value(),
                            "Error al crear cola RabbitMQ: " + ex.getMessage()));
        }
    }

    @DeleteMapping("/queues/{name}")
    @Operation(summary = "Eliminar cola RabbitMQ", description = "Elimina una cola RabbitMQ y opcionalmente su DLQ asociada (?deleteDlq=true)")
    public ResponseEntity<ApiResponseDTO<Void>> deleteQueue(
            @PathVariable String name,
            @RequestParam(defaultValue = "false") boolean deleteDlq
    ) {
        try {
            adminService.deleteQueue(name, deleteDlq);
            return ResponseEntity.ok(ApiResponseDTO.ok(
                    HttpStatus.OK.value(),
                    "Cola '" + name + "' eliminada exitosamente.",
                    null,
                    0L
            ));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponseDTO.error(HttpStatus.BAD_REQUEST.value(),
                            "Error al eliminar cola '" + name + "': " + ex.getMessage()));
        }
    }

    @GetMapping("/exchanges")
    @Operation(summary = "Listar exchanges RabbitMQ", description = "Lista los exchanges personalizados configurados en el clúster RabbitMQ")
    public ResponseEntity<ApiResponseDTO<List<RabbitExchangeInfoDTO>>> listExchanges() {
        try {
            List<RabbitExchangeInfoDTO> exchanges = adminService.listExchanges();
            return ResponseEntity.ok(ApiResponseDTO.ok(
                    HttpStatus.OK.value(),
                    "Exchanges RabbitMQ obtenidos exitosamente.",
                    exchanges,
                    exchanges.size()
            ));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponseDTO.error(HttpStatus.SERVICE_UNAVAILABLE.value(),
                            "Error al listar exchanges RabbitMQ: " + ex.getMessage()));
        }
    }

    @PostMapping("/exchanges")
    @Operation(summary = "Crear exchange RabbitMQ", description = "Declara un exchange (direct o topic) mediante AmqpAdmin")
    public ResponseEntity<ApiResponseDTO<RabbitExchangeInfoDTO>> createExchange(
            @Valid @RequestBody RabbitExchangeRequestDTO request
    ) {
        try {
            RabbitExchangeInfoDTO created = adminService.createExchange(request);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponseDTO.ok(
                            HttpStatus.CREATED.value(),
                            "Exchange '" + created.name() + "' creado exitosamente.",
                            created,
                            1L
                    ));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponseDTO.error(HttpStatus.BAD_REQUEST.value(),
                            "Error al crear exchange: " + ex.getMessage()));
        }
    }

    @DeleteMapping("/exchanges/{name}")
    @Operation(summary = "Eliminar exchange RabbitMQ", description = "Elimina un exchange existente mediante AmqpAdmin")
    public ResponseEntity<ApiResponseDTO<Void>> deleteExchange(@PathVariable String name) {
        try {
            adminService.deleteExchange(name);
            return ResponseEntity.ok(ApiResponseDTO.ok(
                    HttpStatus.OK.value(),
                    "Exchange '" + name + "' eliminado exitosamente.",
                    null,
                    0L
            ));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponseDTO.error(HttpStatus.BAD_REQUEST.value(),
                            "Error al eliminar exchange '" + name + "': " + ex.getMessage()));
        }
    }

    @GetMapping("/bindings")
    @Operation(summary = "Listar bindings RabbitMQ", description = "Lista los enlaces activos entre exchanges y colas desde RabbitMQ Management API")
    public ResponseEntity<ApiResponseDTO<List<RabbitBindingInfoDTO>>> listBindings() {
        List<RabbitBindingInfoDTO> bindings = adminService.listBindings();
        return ResponseEntity.ok(ApiResponseDTO.ok(
                HttpStatus.OK.value(),
                "Bindings RabbitMQ obtenidos exitosamente.",
                bindings,
                bindings.size()
        ));
    }

    @PostMapping("/bindings")
    @Operation(summary = "Crear binding RabbitMQ", description = "Enlaza una cola con un exchange mediante una routingKey")
    public ResponseEntity<ApiResponseDTO<Void>> createBinding(@Valid @RequestBody RabbitBindingRequestDTO request) {
        try {
            adminService.createBinding(request);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponseDTO.ok(
                            HttpStatus.CREATED.value(),
                            "Binding creado entre exchange '" + request.exchangeName() + "' y cola '" + request.queueName()
                                    + "' con routingKey '" + request.routingKey() + "'.",
                            null,
                            0L
                    ));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponseDTO.error(HttpStatus.BAD_REQUEST.value(),
                            "Error al crear binding: " + ex.getMessage()));
        }
    }

    @DeleteMapping("/bindings")
    @Operation(summary = "Eliminar binding RabbitMQ", description = "Remueve el enlace entre un exchange y una cola para la routingKey indicada")
    public ResponseEntity<ApiResponseDTO<Void>> removeBinding(@Valid @RequestBody RabbitBindingRequestDTO request) {
        try {
            adminService.removeBinding(request);
            return ResponseEntity.ok(ApiResponseDTO.ok(
                    HttpStatus.OK.value(),
                    "Binding eliminado entre exchange '" + request.exchangeName() + "' y cola '" + request.queueName() + "'.",
                    null,
                    0L
            ));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponseDTO.error(HttpStatus.BAD_REQUEST.value(),
                            "Error al eliminar binding: " + ex.getMessage()));
        }
    }
}
