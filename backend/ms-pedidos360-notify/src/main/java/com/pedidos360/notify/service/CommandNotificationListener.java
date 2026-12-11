package com.pedidos360.notify.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pedidos360.notify.dto.CommandEnvelope;
import com.pedidos360.notify.dto.DeadLetterRecord;
import com.pedidos360.notify.dto.ProcessedNotificationRecord;
import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/**
 * Consumidores RabbitMQ con ACK manual (channel.basicAck / channel.basicNack(tag, false, false)),
 * control de idempotencia por eventId en caché y simulación controlada de fallo hacia DLQ
 * cuando el mensaje contiene la palabra clave "FALLA".
 */
@Service
public class CommandNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(CommandNotificationListener.class);
    private static final String FAILURE_TRIGGER = "FALLA";

    private final ObjectMapper objectMapper;
    private final NotificationStoreService storeService;

    public CommandNotificationListener(ObjectMapper objectMapper, NotificationStoreService storeService) {
        this.objectMapper = objectMapper;
        this.storeService = storeService;
    }

    @RabbitListener(queues = "${pedidos360.rabbitmq.queues.email:q.cmd.email}")
    public void onEmailCommand(
            Message message,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag
    ) throws IOException {
        handleMessage("EMAIL", "q.cmd.email", "q.cmd.email.dlq", message, channel, deliveryTag);
    }

    @RabbitListener(queues = "${pedidos360.rabbitmq.queues.kitchen:q.cmd.kitchen}")
    public void onKitchenCommand(
            Message message,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag
    ) throws IOException {
        handleMessage("KITCHEN", "q.cmd.kitchen", "q.cmd.kitchen.dlq", message, channel, deliveryTag);
    }

    @RabbitListener(queues = "${pedidos360.rabbitmq.queues.invoice:q.cmd.invoice}")
    public void onInvoiceCommand(
            Message message,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag
    ) throws IOException {
        handleMessage("INVOICE", "q.cmd.invoice", "q.cmd.invoice.dlq", message, channel, deliveryTag);
    }

    private void handleMessage(
            String channelLabel,
            String sourceQueue,
            String targetDlq,
            Message message,
            Channel channel,
            long deliveryTag
    ) throws IOException {
        String rawBody = new String(message.getBody(), StandardCharsets.UTF_8);
        String exchange = message.getMessageProperties().getReceivedExchange();
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();

        CommandEnvelope envelope = tryParseEnvelope(rawBody);
        String eventId = resolveEventId(envelope, message);
        String type = envelope != null && envelope.type() != null ? envelope.type() : "RAW_" + channelLabel;
        String traceId = envelope != null && envelope.traceId() != null ? envelope.traceId() : "N/A";
        String correlationId = envelope != null && envelope.correlationId() != null
                ? envelope.correlationId()
                : message.getMessageProperties().getCorrelationId();

        try {
            // 1. Simulación de fallo controlado: cualquier mensaje que contenga "FALLA" -> NACK sin reencolar -> DLQ
            if (rawBody.toUpperCase(Locale.ROOT).contains(FAILURE_TRIGGER)) {
                String reason = "Fallo controlado detectado (mensaje contiene '" + FAILURE_TRIGGER
                        + "'). Enviado vía cmd.dead.dlx hacia " + targetDlq;

                log.error(
                        "[DLQ-ROUTING][{}] MENSAJE MUERTO DETECTADO | queue={} -> targetDlq={} | exchange={} | routingKey={} | eventId={} | type={} | traceId={} | correlationId={} | payload={}",
                        channelLabel, sourceQueue, targetDlq, exchange, routingKey, eventId, type, traceId, correlationId, rawBody
                );

                storeService.recordDeadLetter(new DeadLetterRecord(
                        eventId, type, sourceQueue, targetDlq, exchange, routingKey,
                        traceId, correlationId, reason, rawBody, Instant.now()
                ));

                // multiple=false, requeue=false -> RabbitMQ enruta por x-dead-letter-exchange (cmd.dead.dlx) a *.dlq
                channel.basicNack(deliveryTag, false, false);
                return;
            }

            // 2. Control de idempotencia por eventId (composite por cola + eventId para no colisionar entre colas si un mismo evento se fan-out)
            String idempotencyKey = sourceQueue + "::" + eventId;
            if (storeService.isAlreadyProcessed(idempotencyKey)) {
                log.warn(
                        "[IDEMPOTENCY][{}] Mensaje duplicado omitido | queue={} | eventId={} | routingKey={} | traceId={}",
                        channelLabel, sourceQueue, eventId, routingKey, traceId
                );
                channel.basicAck(deliveryTag, false);
                return;
            }

            // 3. Procesamiento de negocio del comando
            ProcessedNotificationRecord processed = new ProcessedNotificationRecord(
                    idempotencyKey,
                    type,
                    sourceQueue,
                    exchange,
                    routingKey,
                    traceId,
                    correlationId,
                    rawBody,
                    Instant.now()
            );

            boolean newlyRegistered = storeService.registerIfAbsent(processed);
            if (!newlyRegistered) {
                log.warn("[IDEMPOTENCY][{}] Duplicado concurrente omitido | queue={} | eventId={}",
                        channelLabel, sourceQueue, eventId);
                channel.basicAck(deliveryTag, false);
                return;
            }

            log.info(
                    "[ACK][{}] Notificación procesada correctamente | queue={} | exchange={} | routingKey={} | eventId={} | type={} | traceId={} | correlationId={}",
                    channelLabel, sourceQueue, exchange, routingKey, eventId, type, traceId, correlationId
            );

            channel.basicAck(deliveryTag, false);
        } catch (Exception ex) {
            String reason = "Error inesperado procesando mensaje: " + ex.getMessage();
            log.error(
                    "[DLQ-ERROR][{}] Error irrecuperable -> NACK sin reencolar hacia {} | queue={} | eventId={} | causa={} | payload={}",
                    channelLabel, targetDlq, sourceQueue, eventId, ex.getMessage(), rawBody, ex
            );
            storeService.recordDeadLetter(new DeadLetterRecord(
                    eventId, type, sourceQueue, targetDlq, exchange, routingKey,
                    traceId, correlationId, reason, rawBody, Instant.now()
            ));
            channel.basicNack(deliveryTag, false, false);
        }
    }

    private CommandEnvelope tryParseEnvelope(String rawBody) {
        try {
            return objectMapper.readValue(rawBody, CommandEnvelope.class);
        } catch (Exception ignored) {
            return null;
        }
    }

    private String resolveEventId(CommandEnvelope envelope, Message message) {
        if (envelope != null && envelope.eventId() != null && !envelope.eventId().isBlank()) {
            return envelope.eventId().trim();
        }
        String amqpMessageId = message.getMessageProperties().getMessageId();
        if (amqpMessageId != null && !amqpMessageId.isBlank()) {
            return amqpMessageId.trim();
        }
        return "auto-" + UUID.randomUUID();
    }
}
