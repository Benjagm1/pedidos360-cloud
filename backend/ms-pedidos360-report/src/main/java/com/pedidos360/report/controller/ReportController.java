package com.pedidos360.report.controller;

import com.pedidos360.report.dto.ApiResponseDTO;
import com.pedidos360.report.dto.KpiReportResponse;
import com.pedidos360.report.dto.TopProductDTO;
import com.pedidos360.report.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/report")
@PreAuthorize("hasRole('Admin')")
@Tag(name = "Reportes y KPIs", description = "Consultas analíticas de solo lectura alimentadas vía Kafka (requiere rol Admin)")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/kpis")
    @Operation(summary = "Obtener KPIs de ventas y despacho", description = "Ventas totales, ventas por hora, lead time promedio CREADO->ENTREGADO y conteo por estado activo")
    public ResponseEntity<ApiResponseDTO<KpiReportResponse>> getKpis(
            @RequestParam(defaultValue = "last24h") String range
    ) {
        try {
            KpiReportResponse kpis = reportService.getKpis(range);
            return ResponseEntity.ok(ApiResponseDTO.ok(
                    HttpStatus.OK.value(),
                    "KPIs obtenidos exitosamente para el rango '" + range + "'.",
                    kpis,
                    1L
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponseDTO.error(HttpStatus.BAD_REQUEST.value(), ex.getMessage()));
        }
    }

    @GetMapping("/top-products")
    @Operation(summary = "Ranking de productos más vendidos", description = "Retorna el ranking de productos por cantidad vendida e ingresos en el rango indicado")
    public ResponseEntity<ApiResponseDTO<List<TopProductDTO>>> getTopProducts(
            @RequestParam(defaultValue = "last7d") String range,
            @RequestParam(defaultValue = "10") int limit
    ) {
        try {
            List<TopProductDTO> top = reportService.getTopProducts(range, limit);
            return ResponseEntity.ok(ApiResponseDTO.ok(
                    HttpStatus.OK.value(),
                    "Ranking de productos obtenido exitosamente para el rango '" + range + "'.",
                    top,
                    top.size()
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponseDTO.error(HttpStatus.BAD_REQUEST.value(), ex.getMessage()));
        }
    }
}
