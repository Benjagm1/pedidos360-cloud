package com.pedidos360.orders.service;

import com.pedidos360.orders.dto.AuditTimelinePayload;
import com.pedidos360.orders.dto.CommandMessagePayload;
import com.pedidos360.orders.dto.EventEnvelope;
import com.pedidos360.orders.dto.OrderEventPayload;
import com.pedidos360.orders.dto.OrderResponse;
import com.pedidos360.orders.model.Order;
import com.pedidos360.orders.model.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Set;

/**
 * Publicador unificado de comandos (RabbitMQ: cmd.direct / cmd.topic)
 * y eventos de dominio/auditoría (Kafka: orders.events / audit.timeline).
 */
@Service
public class OrderMessagingPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderMessagingPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${pedidos360.rabbitmq.exchanges.direct:cmd.direct}")
    private String cmdDirectExchange;

    @Value("${pedidos360.rabbitmq.exchanges.topic:cmd.topic}")
    private String cmdTopicExchange;

    @Value("${pedidos360.rabbitmq.routing-keys.direct-email:email.send}")
    private String directEmailKey;

    @Value("${pedidos360.rabbitmq.routing-keys.direct-kitchen:kitchen.ticket}")
    private String directKitchenKey;

    @Value("${pedidos360.rabbitmq.routing-keys.direct-invoice:invoice.gen}")
    private String directInvoiceKey;

    @Value("${pedidos360.rabbitmq.routing-keys.topic-email-high:email.send.high}")
    private String topicEmailHighKey;

    @Value("${pedidos360.rabbitmq.routing-keys.topic-kitchen-thermal:kitchen.ticket.thermal}")
    private String topicKitchenThermalKey;

    @Value("${pedidos360.rabbitmq.routing-keys.topic-invoice-pdf:invoice.gen.pdf}")
    private String topicInvoicePdfKey;

    @Value("${pedidos360.kafka.topics.orders-events:orders.events}")
    private String ordersEventsTopic;

    @Value("${pedidos360.kafka.topics.audit-timeline:audit.timeline}")
    private String auditTimelineTopic;

    public OrderMessagingPublisher(RabbitTemplate rabbitTemplate, KafkaTemplate<String, Object> kafkaTemplate) {
        this.rabbitTemplate = rabbitTemplate;
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishOrderLifecycleEvents(
            Order order,
            OrderStatus previousStatus,
            String traceId,
            String correlationId,
            String actor,
            String actorEmail,
            Set<String> actorRoles,
            String sourceIp,
            String endpoint
    ) {
        publishKafkaOrderEvent(order, previousStatus, traceId, correlationId);
        publishKafkaAuditTimeline(order, previousStatus, traceId, correlationId, actor, actorEmail, actorRoles, sourceIp, endpoint);
        publishRabbitCommands(order, traceId, correlationId);
    }

    private void publishKafkaOrderEvent(Order order, OrderStatus previousStatus, String traceId, String correlationId) {
        OrderResponse response = OrderResponse.from(order);
        OrderEventPayload payload = new OrderEventPayload(
                order.getId(),
                order.getCustomerEmail(),
                previousStatus,
                order.getStatus(),
                order.getTotalAmount(),
                order.getNotes(),
                response.items(),
                order.getCreatedAt(),
                order.getAcceptedAt(),
                order.getDeliveredAt()
        );

        String eventType = order.getStatus().getKafkaEventType();
        EventEnvelope<OrderEventPayload> envelope = EventEnvelope.of(eventType, traceId, correlationId, payload);

        try {
            kafkaTemplate.send(ordersEventsTopic, String.valueOf(order.getId()), envelope)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("Error publicando evento Kafka '{}' en '{}' para orderId={}: {}",
                                    eventType, ordersEventsTopic, order.getId(), ex.getMessage());
                        } else {
                            log.info("Evento Kafka '{}' publicado en '{}' [partition={}, offset={}] eventId={} orderId={}",
                                    eventType,
                                    ordersEventsTopic,
                                    result.getRecordMetadata().partition(),
                                    result.getRecordMetadata().offset(),
                                    envelope.eventId(),
                                    order.getId());
                        }
                    });
        } catch (Exception ex) {
            log.error("Excepción enviando evento Kafka '{}' para orderId={}: {}", eventType, order.getId(), ex.getMessage());
        }
    }

    private void publishKafkaAuditTimeline(
            Order order,
            OrderStatus previousStatus,
            String traceId,
            String correlationId,
            String actor,
            String actorEmail,
            Set<String> actorRoles,
            String sourceIp,
            String endpoint
    ) {
        String action = previousStatus == null
                ? "ORDER_CREATED"
                : "ORDER_STATUS_CHANGED_" + previousStatus.name() + "_TO_" + order.getStatus().name();

        AuditTimelinePayload auditPayload = new AuditTimelinePayload(
                actor,
                actorEmail,
                actorRoles,
                action,
                "ORDER",
                String.valueOf(order.getId()),
                previousStatus != null ? previousStatus.name() : null,
                order.getStatus().name(),
                "Pedido #" + order.getId() + " (" + order.getCustomerEmail() + ") total=" + order.getTotalAmount(),
                Instant.now(),
                "ms-pedidos360-orders",
                sourceIp,
                endpoint
        );

        EventEnvelope<AuditTimelinePayload> envelope = EventEnvelope.of(
                "AuditTimelineRecorded", traceId, correlationId, auditPayload
        );

        try {
            kafkaTemplate.send(auditTimelineTopic, String.valueOf(order.getId()), envelope)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("Error publicando auditoría en '{}' para orderId={}: {}",
                                    auditTimelineTopic, order.getId(), ex.getMessage());
                        } else {
                            log.info("Auditoría publicada en '{}' [partition={}, offset={}] actor='{}' action='{}'",
                                    auditTimelineTopic,
                                    result.getRecordMetadata().partition(),
                                    result.getRecordMetadata().offset(),
                                    actor,
                                    action);
                        }
                    });
        } catch (Exception ex) {
            log.error("Excepción enviando auditoría Kafka para orderId={}: {}", order.getId(), ex.getMessage());
        }
    }

    private void publishRabbitCommands(Order order, String traceId, String correlationId) {
        switch (order.getStatus()) {
            case CREADO -> {
                sendCommand(cmdDirectExchange, directEmailKey, "CommandEmailSend", order, "EMAIL", "NORMAL",
                        "Confirmación de recepción del pedido #" + order.getId(), traceId, correlationId);
                sendCommand(cmdTopicExchange, topicEmailHighKey, "CommandEmailSendHigh", order, "EMAIL", "HIGH",
                        "Alerta prioritaria: nuevo pedido #" + order.getId() + " recibido", traceId, correlationId);
            }
            case ACEPTADO -> {
                sendCommand(cmdDirectExchange, directEmailKey, "CommandEmailSend", order, "EMAIL", "NORMAL",
                        "Tu pedido #" + order.getId() + " fue ACEPTADO", traceId, correlationId);
                sendCommand(cmdDirectExchange, directKitchenKey, "CommandKitchenTicket", order, "KITCHEN", "NORMAL",
                        "Comanda estándar para pedido #" + order.getId(), traceId, correlationId);
                sendCommand(cmdDirectExchange, directInvoiceKey, "CommandInvoiceGen", order, "INVOICE", "NORMAL",
                        "Generación de boleta/factura para pedido #" + order.getId(), traceId, correlationId);

                sendCommand(cmdTopicExchange, topicEmailHighKey, "CommandEmailSendHigh", order, "EMAIL", "HIGH",
                        "Notificación prioritaria de aceptación pedido #" + order.getId(), traceId, correlationId);
                sendCommand(cmdTopicExchange, topicKitchenThermalKey, "CommandKitchenTicketThermal", order, "KITCHEN", "HIGH",
                        "Impresión térmica inmediata pedido #" + order.getId(), traceId, correlationId);
                sendCommand(cmdTopicExchange, topicInvoicePdfKey, "CommandInvoiceGenPdf", order, "INVOICE", "HIGH",
                        "Generación PDF tributario pedido #" + order.getId(), traceId, correlationId);
            }
            case EN_PREPARACION -> {
                sendCommand(cmdDirectExchange, directKitchenKey, "CommandKitchenTicket", order, "KITCHEN", "NORMAL",
                        "Pedido #" + order.getId() + " ingresó a EN_PREPARACIÓN", traceId, correlationId);
                sendCommand(cmdTopicExchange, topicKitchenThermalKey, "CommandKitchenTicketThermal", order, "KITCHEN", "HIGH",
                        "Actualización térmica EN_PREPARACIÓN pedido #" + order.getId(), traceId, correlationId);
            }
            case DESPACHADO -> {
                sendCommand(cmdDirectExchange, directEmailKey, "CommandEmailSend", order, "EMAIL", "NORMAL",
                        "Tu pedido #" + order.getId() + " fue DESPACHADO", traceId, correlationId);
                sendCommand(cmdTopicExchange, topicEmailHighKey, "CommandEmailSendHigh", order, "EMAIL", "HIGH",
                        "Tracking en ruta para pedido #" + order.getId(), traceId, correlationId);
            }
            case ENTREGADO -> {
                sendCommand(cmdDirectExchange, directEmailKey, "CommandEmailSend", order, "EMAIL", "NORMAL",
                        "Tu pedido #" + order.getId() + " fue ENTREGADO", traceId, correlationId);
                sendCommand(cmdDirectExchange, directInvoiceKey, "CommandInvoiceGen", order, "INVOICE", "NORMAL",
                        "Cierre de comprobante pedido #" + order.getId(), traceId, correlationId);
                sendCommand(cmdTopicExchange, topicInvoicePdfKey, "CommandInvoiceGenPdf", order, "INVOICE", "HIGH",
                        "Envío de documento PDF final pedido #" + order.getId(), traceId, correlationId);
            }
            case CANCELADO -> {
                sendCommand(cmdDirectExchange, directEmailKey, "CommandEmailSend", order, "EMAIL", "NORMAL",
                        "Tu pedido #" + order.getId() + " fue CANCELADO", traceId, correlationId);
                sendCommand(cmdTopicExchange, topicEmailHighKey, "CommandEmailSendHigh", order, "EMAIL", "HIGH",
                        "Alerta de cancelación pedido #" + order.getId(), traceId, correlationId);
            }
        }
    }

    private void sendCommand(
            String exchange,
            String routingKey,
            String commandType,
            Order order,
            String channel,
            String priority,
            String summary,
            String traceId,
            String correlationId
    ) {
        CommandMessagePayload payload = new CommandMessagePayload(
                order.getId(),
                order.getCustomerEmail(),
                order.getStatus().name(),
                channel,
                priority,
                order.getTotalAmount(),
                summary,
                order.getNotes()
        );
        EventEnvelope<CommandMessagePayload> envelope = EventEnvelope.of(commandType, traceId, correlationId, payload);

        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, envelope);
            log.info("Comando RabbitMQ '{}' publicado en exchange='{}' routingKey='{}' eventId={} orderId={}",
                    commandType, exchange, routingKey, envelope.eventId(), order.getId());
        } catch (Exception ex) {
            log.error("Error publicando comando RabbitMQ '{}' en exchange='{}' routingKey='{}' orderId={}: {}",
                    commandType, exchange, routingKey, order.getId(), ex.getMessage());
        }
    }
}
