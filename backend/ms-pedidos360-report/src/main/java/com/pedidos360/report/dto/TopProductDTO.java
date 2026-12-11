package com.pedidos360.report.dto;

import java.math.BigDecimal;

public record TopProductDTO(
        Long productId,
        String productName,
        long totalQuantitySold,
        BigDecimal totalRevenue,
        long ordersCount
) {
}
