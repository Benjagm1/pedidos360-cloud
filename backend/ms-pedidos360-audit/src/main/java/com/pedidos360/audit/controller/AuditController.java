package com.pedidos360.audit.controller;

import com.pedidos360.audit.dto.ApiResponseDTO;
import com.pedidos360.audit.dto.AuditRecordDTO;
import com.pedidos360.audit.service.AuditQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@RequestMapping("/api/audit")
@PreAuthorize("hasAnyRole('Admin', 'Auditor')")
@Tag(name = "Auditoría Inmutable", description = "Consulta de solo lectura de registros inmutables de auditoría (roles Admin y Auditor)")
public class AuditController {

    private final AuditQueryService auditQueryService;

    public AuditController(AuditQueryService auditQueryService) {
        this.auditQueryService = auditQueryService;
    }

    @GetMapping
    @Operation(summary = "Consultar registros de auditoría", description = "Filtra por actorEmail, orderId, action, from y to (ISO-8601 o YYYY-MM-DD)")
    public ResponseEntity<ApiResponseDTO<List<AuditRecordDTO>>> getAuditRecords(
            @RequestParam(required = false) String actorEmail,
            @RequestParam(required = false) Long orderId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to
    ) {
        try {
            Instant fromInstant = parseDateTime(from, true);
            Instant toInstant = parseDateTime(to, false);

            List<AuditRecordDTO> records = auditQueryService.search(actorEmail, orderId, action, fromInstant, toInstant);
            return ResponseEntity.ok(ApiResponseDTO.ok(
                    HttpStatus.OK.value(),
                    "Registros de auditoría obtenidos exitosamente.",
                    records,
                    records.size()
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponseDTO.error(HttpStatus.BAD_REQUEST.value(), ex.getMessage()));
        }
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
}
