package com.pedidos360.report.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pedidos360.report.dto.OrderEventEnvelope;
import com.pedidos360.report.model.OrderMetric;
import com.pedidos360.report.model.ProductSaleRecord;
import com.pedidos360.report.repository.OrderMetricRepository;
import com.pedidos360.report.repository.ProductSaleRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

/**
 * Consumidor Kafka del tópico orders.events que actualiza las proyecciones analíticas en pedidos_report.
 * Ante errores de deserialización o fallo irrecuperable, DefaultErrorHandler reintenta 3 veces y deriva a orders.events.DLT.
 */
@Service
public class OrderEventsReportConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventsReportConsumer.class);

    private final ObjectMapper objectMapper;
    private final OrderMetricRepository orderMetricRepository;
    private final ProductSaleRecordRepository productSaleRecordRepository;

    public OrderEventsReportConsumer(
            ObjectMapper objectMapper,
            OrderMetricRepository orderMetricRepository,
            ProductSaleRecordRepository productSaleRecordRepository
    ) {
        this.objectMapper = objectMapper;
        this.orderMetricRepository = orderMetricRepository;
        this.productSaleRecordRepository = productSaleRecordRepository;
    }

    @KafkaListener(
            topics = "${pedidos360.kafka.topics.orders-events:orders.events}",
            groupId = "${pedidos360.kafka.groups.report:pedidos360-report-group}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void onOrderEvent(String rawMessage) throws Exception {
        OrderEventEnvelope envelope = objectMapper.readValue(rawMessage, OrderEventEnvelope.class);
        if (envelope == null || envelope.payload() == null || envelope.payload().orderId() == null) {
            throw new IllegalArgumentException("Evento Kafka orders.events inválido o sin orderId: " + rawMessage);
        }

        OrderEventEnvelope.OrderEventData data = envelope.payload();
        Long orderId = data.orderId();

        OrderMetric metric = orderMetricRepository.findById(orderId).orElseGet(OrderMetric::new);
        metric.setOrderId(orderId);
        metric.setCustomerEmail(data.customerEmail());
        metric.setCurrentStatus(data.currentStatus() != null ? data.currentStatus() : "CREADO");
        metric.setTotalAmount(data.totalAmount() != null ? data.totalAmount() : BigDecimal.ZERO);

        Instant createdAt = data.createdAt() != null
                ? data.createdAt()
                : (metric.getCreatedAt() != null ? metric.getCreatedAt() : Instant.now());
        metric.setCreatedAt(createdAt);

        if (data.acceptedAt() != null) {
            metric.setAcceptedAt(data.acceptedAt());
        }
        if (data.deliveredAt() != null) {
            metric.setDeliveredAt(data.deliveredAt());
        }

        if (metric.getCreatedAt() != null && metric.getDeliveredAt() != null) {
            double minutes = Duration.between(metric.getCreatedAt(), metric.getDeliveredAt()).toSeconds() / 60.0;
            metric.setLeadTimeMinutes(Math.round(Math.max(0.0, minutes) * 100.0) / 100.0);
        }

        metric.setLastEventId(envelope.eventId());
        metric.setUpdatedAt(Instant.now());
        orderMetricRepository.save(metric);

        // Sincronizar detalle de productos vendidos para ranking top-products
        if (data.items() != null && !data.items().isEmpty()) {
            productSaleRecordRepository.deleteByOrderId(orderId);
            for (OrderEventEnvelope.OrderItemData item : data.items()) {
                ProductSaleRecord sale = new ProductSaleRecord();
                sale.setOrderId(orderId);
                sale.setProductId(item.productId());
                sale.setProductName(item.productName() != null ? item.productName() : "Producto #" + item.productId());
                sale.setQuantity(item.quantity() != null ? item.quantity() : 1);
                BigDecimal subtotal = item.subtotal() != null
                        ? item.subtotal()
                        : (item.unitPrice() != null
                            ? item.unitPrice().multiply(BigDecimal.valueOf(sale.getQuantity()))
                            : BigDecimal.ZERO);
                sale.setSubtotal(subtotal);
                sale.setOrderStatus(metric.getCurrentStatus());
                sale.setRecordedAt(createdAt);
                productSaleRecordRepository.save(sale);
            }
        }

        log.info("[REPORT-KAFKA] Métrica actualizada orderId={} status={} eventType={} eventId={}",
                orderId, metric.getCurrentStatus(), envelope.type(), envelope.eventId());
    }
}
