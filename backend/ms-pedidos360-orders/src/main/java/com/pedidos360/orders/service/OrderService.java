package com.pedidos360.orders.service;

import com.pedidos360.orders.dto.OrderCreateRequest;
import com.pedidos360.orders.dto.OrderItemRequest;
import com.pedidos360.orders.dto.OrderResponse;
import com.pedidos360.orders.dto.OrderStatusUpdateRequest;
import com.pedidos360.orders.exception.InvalidOrderTransitionException;
import com.pedidos360.orders.exception.OrderNotFoundException;
import com.pedidos360.orders.model.Order;
import com.pedidos360.orders.model.OrderItem;
import com.pedidos360.orders.model.OrderStatus;
import com.pedidos360.orders.repository.OrderRepository;
import com.pedidos360.security.JwtUserContext;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final CatalogClient catalogClient;
    private final OrderMessagingPublisher messagingPublisher;

    public OrderService(
            OrderRepository orderRepository,
            CatalogClient catalogClient,
            OrderMessagingPublisher messagingPublisher
    ) {
        this.orderRepository = orderRepository;
        this.catalogClient = catalogClient;
        this.messagingPublisher = messagingPublisher;
    }

    @Transactional
    public OrderResponse createOrder(
            OrderCreateRequest request,
            String traceId,
            String correlationId,
            String sourceIp,
            String endpoint
    ) {
        String effectiveTraceId = resolveOrGenerate(traceId);

        Order order = new Order();
        order.setCustomerEmail(request.customerEmail().trim());
        order.setStatus(OrderStatus.CREADO);
        order.setNotes(request.notes() != null ? request.notes().trim() : null);
        order.setCreatedAt(Instant.now());

        for (OrderItemRequest itemReq : request.items()) {
            OrderItem item = new OrderItem(
                    itemReq.productId(),
                    itemReq.productName().trim(),
                    itemReq.quantity(),
                    itemReq.unitPrice()
            );
            order.addItem(item);
        }
        order.recalculateTotal();

        Order saved = orderRepository.save(order);
        String effectiveCorrelationId = resolveOrGenerate(correlationId, "order-" + saved.getId());

        log.info("Pedido creado id={} customer='{}' total={} status={}",
                saved.getId(), saved.getCustomerEmail(), saved.getTotalAmount(), saved.getStatus());

        messagingPublisher.publishOrderLifecycleEvents(
                saved,
                null,
                effectiveTraceId,
                effectiveCorrelationId,
                JwtUserContext.getUsername().orElse("anonymous"),
                JwtUserContext.getEmail().orElse(saved.getCustomerEmail()),
                JwtUserContext.getRoles(),
                sourceIp,
                endpoint
        );

        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException("Pedido no encontrado con id=" + id));
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> searchOrders(OrderStatus status, Instant from, Instant to) {
        Specification<Order> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        return orderRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt"))
                .stream()
                .map(OrderResponse::from)
                .toList();
    }

    @Transactional
    public OrderResponse updateOrderStatus(
            Long id,
            OrderStatusUpdateRequest request,
            String traceId,
            String correlationId,
            String sourceIp,
            String endpoint
    ) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException("Pedido no encontrado con id=" + id));

        OrderStatus currentStatus = order.getStatus();
        OrderStatus targetStatus = request.status();

        // Regla estricta explícita: prohibido pasar a DESPACHADO sin haber pasado previamente por ACEPTADO
        if (targetStatus == OrderStatus.DESPACHADO && order.getAcceptedAt() == null) {
            throw new InvalidOrderTransitionException(
                    "Transición prohibida: el pedido #" + id + " no puede pasar a DESPACHADO sin haber pasado previamente por ACEPTADO.");
        }

        if (!currentStatus.canTransitionTo(targetStatus)) {
            throw new InvalidOrderTransitionException(
                    "Transición de estado inválida para pedido #" + id + ": " + currentStatus + " -> " + targetStatus
                            + ". Transiciones permitidas desde " + currentStatus + ": " + currentStatus.allowedNextStatuses());
        }

        String effectiveTraceId = resolveOrGenerate(traceId);
        String effectiveCorrelationId = resolveOrGenerate(correlationId, "order-" + id);

        // Al cambiar estado a ACEPTADO, descontar stock de todos los productos en ms-pedidos360-catalog
        if (targetStatus == OrderStatus.ACEPTADO) {
            for (OrderItem item : order.getItems()) {
                catalogClient.decrementStock(item.getProductId(), item.getQuantity(), effectiveTraceId, effectiveCorrelationId);
            }
            order.setAcceptedAt(Instant.now());
        }

        if (targetStatus == OrderStatus.ENTREGADO) {
            order.setDeliveredAt(Instant.now());
        }

        if (request.notes() != null && !request.notes().isBlank()) {
            order.setNotes(request.notes().trim());
        }

        order.setStatus(targetStatus);
        Order updated = orderRepository.save(order);

        log.info("Estado de pedido #{} actualizado: {} -> {}", id, currentStatus, targetStatus);

        messagingPublisher.publishOrderLifecycleEvents(
                updated,
                currentStatus,
                effectiveTraceId,
                effectiveCorrelationId,
                JwtUserContext.getUsername().orElse("anonymous"),
                JwtUserContext.getEmail().orElse(updated.getCustomerEmail()),
                Set.copyOf(JwtUserContext.getRoles()),
                sourceIp,
                endpoint
        );

        return OrderResponse.from(updated);
    }

    private String resolveOrGenerate(String value) {
        return value != null && !value.isBlank() ? value.trim() : UUID.randomUUID().toString();
    }

    private String resolveOrGenerate(String value, String fallback) {
        return value != null && !value.isBlank() ? value.trim() : fallback;
    }
}
