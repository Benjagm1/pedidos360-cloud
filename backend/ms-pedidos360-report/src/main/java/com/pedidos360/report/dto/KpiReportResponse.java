package com.pedidos360.report.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record KpiReportResponse(
        String range,
        Instant from,
        Instant to,
        BigDecimal totalSales,
        long totalOrders,
        long deliveredOrdersCount,
        Double averageLeadTimeMinutes,
        Map<String, Long> activeOrdersByStatus,
        Map<String, Long> ordersByStatus,
        List<HourlySalesDTO> salesByHour
) {
    public record HourlySalesDTO(
            String hour,
            long ordersCount,
            BigDecimal totalSales
    ) {
    }
}
