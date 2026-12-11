package com.pedidos360.report.service;

import com.pedidos360.report.dto.KpiReportResponse;
import com.pedidos360.report.dto.TopProductDTO;
import com.pedidos360.report.model.OrderMetric;
import com.pedidos360.report.model.ProductSaleRecord;
import com.pedidos360.report.repository.OrderMetricRepository;
import com.pedidos360.report.repository.ProductSaleRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class ReportService {

    private static final Set<String> ACTIVE_STATUSES = Set.of("CREADO", "ACEPTADO", "EN_PREPARACION", "DESPACHADO");
    private static final DateTimeFormatter HOUR_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:00'Z'").withZone(ZoneOffset.UTC);

    private final OrderMetricRepository orderMetricRepository;
    private final ProductSaleRecordRepository productSaleRecordRepository;

    public ReportService(
            OrderMetricRepository orderMetricRepository,
            ProductSaleRecordRepository productSaleRecordRepository
    ) {
        this.orderMetricRepository = orderMetricRepository;
        this.productSaleRecordRepository = productSaleRecordRepository;
    }

    @Transactional(readOnly = true)
    public KpiReportResponse getKpis(String range) {
        String normalizedRange = (range == null || range.isBlank()) ? "last24h" : range.trim();
        Instant now = Instant.now();
        Instant from = resolveFromInstant(normalizedRange, now);

        List<OrderMetric> metrics = from != null
                ? orderMetricRepository.findByCreatedAtGreaterThanEqualOrderByCreatedAtAsc(from)
                : orderMetricRepository.findAllByOrderByCreatedAtAsc();

        BigDecimal totalSales = BigDecimal.ZERO;
        Map<String, Long> ordersByStatus = new LinkedHashMap<>();
        Map<String, Long> activeOrdersByStatus = new LinkedHashMap<>();
        for (String st : List.of("CREADO", "ACEPTADO", "EN_PREPARACION", "DESPACHADO", "ENTREGADO", "CANCELADO")) {
            ordersByStatus.put(st, 0L);
            if (ACTIVE_STATUSES.contains(st)) {
                activeOrdersByStatus.put(st, 0L);
            }
        }

        Map<Instant, BigDecimal> salesByHourAmount = new TreeMap<>();
        Map<Instant, Long> salesByHourCount = new TreeMap<>();

        double leadTimeSum = 0.0;
        long deliveredCount = 0L;

        for (OrderMetric m : metrics) {
            String st = m.getCurrentStatus() != null ? m.getCurrentStatus() : "CREADO";
            ordersByStatus.merge(st, 1L, Long::sum);
            if (ACTIVE_STATUSES.contains(st)) {
                activeOrdersByStatus.merge(st, 1L, Long::sum);
            }

            if (!"CANCELADO".equals(st)) {
                BigDecimal amount = m.getTotalAmount() != null ? m.getTotalAmount() : BigDecimal.ZERO;
                totalSales = totalSales.add(amount);

                Instant hourBucket = m.getCreatedAt().truncatedTo(ChronoUnit.HOURS);
                salesByHourAmount.merge(hourBucket, amount, BigDecimal::add);
                salesByHourCount.merge(hourBucket, 1L, Long::sum);
            }

            if ("ENTREGADO".equals(st) && m.getLeadTimeMinutes() != null) {
                leadTimeSum += m.getLeadTimeMinutes();
                deliveredCount++;
            }
        }

        Double averageLeadTimeMinutes = deliveredCount > 0
                ? Math.round((leadTimeSum / deliveredCount) * 100.0) / 100.0
                : 0.0;

        List<KpiReportResponse.HourlySalesDTO> hourlyList = new ArrayList<>();
        for (Map.Entry<Instant, BigDecimal> entry : salesByHourAmount.entrySet()) {
            Instant hour = entry.getKey();
            hourlyList.add(new KpiReportResponse.HourlySalesDTO(
                    HOUR_FORMATTER.format(hour),
                    salesByHourCount.getOrDefault(hour, 0L),
                    entry.getValue()
            ));
        }

        return new KpiReportResponse(
                normalizedRange,
                from,
                now,
                totalSales,
                metrics.size(),
                deliveredCount,
                averageLeadTimeMinutes,
                activeOrdersByStatus,
                ordersByStatus,
                hourlyList
        );
    }

    @Transactional(readOnly = true)
    public List<TopProductDTO> getTopProducts(String range, int limit) {
        String normalizedRange = (range == null || range.isBlank()) ? "last7d" : range.trim();
        Instant now = Instant.now();
        Instant from = resolveFromInstant(normalizedRange, now);

        List<ProductSaleRecord> records = from != null
                ? productSaleRecordRepository.findByRecordedAtGreaterThanEqual(from)
                : productSaleRecordRepository.findAll();

        Map<Long, ProductAggregate> aggregates = new HashMap<>();
        for (ProductSaleRecord rec : records) {
            if ("CANCELADO".equals(rec.getOrderStatus())) {
                continue;
            }
            ProductAggregate agg = aggregates.computeIfAbsent(
                    rec.getProductId(),
                    id -> new ProductAggregate(id, rec.getProductName())
            );
            agg.totalQuantity += rec.getQuantity();
            agg.totalRevenue = agg.totalRevenue.add(rec.getSubtotal() != null ? rec.getSubtotal() : BigDecimal.ZERO);
            agg.orderIds.add(rec.getOrderId());
        }

        int safeLimit = Math.max(1, Math.min(limit, 100));
        return aggregates.values().stream()
                .sorted(Comparator.comparingLong((ProductAggregate a) -> a.totalQuantity).reversed()
                        .thenComparing((ProductAggregate a) -> a.totalRevenue, Comparator.reverseOrder()))
                .limit(safeLimit)
                .map(a -> new TopProductDTO(
                        a.productId,
                        a.productName,
                        a.totalQuantity,
                        a.totalRevenue,
                        a.orderIds.size()
                ))
                .toList();
    }

    private Instant resolveFromInstant(String range, Instant now) {
        return switch (range.toLowerCase(Locale.ROOT)) {
            case "last24h", "24h" -> now.minus(Duration.ofHours(24));
            case "last7d", "7d" -> now.minus(Duration.ofDays(7));
            case "last30d", "30d" -> now.minus(Duration.ofDays(30));
            case "all" -> null;
            default -> throw new IllegalArgumentException(
                    "Rango inválido '" + range + "'. Valores soportados: last24h, last7d, last30d, all.");
        };
    }

    private static final class ProductAggregate {
        final Long productId;
        final String productName;
        long totalQuantity = 0L;
        BigDecimal totalRevenue = BigDecimal.ZERO;
        final Set<Long> orderIds = new HashSet<>();

        ProductAggregate(Long productId, String productName) {
            this.productId = productId;
            this.productName = productName;
        }
    }
}
