package com.pedidos360.mqadmin.service;

import com.pedidos360.mqadmin.dto.QueueRequestDTO;
import com.pedidos360.mqadmin.dto.RabbitBindingInfoDTO;
import com.pedidos360.mqadmin.dto.RabbitBindingRequestDTO;
import com.pedidos360.mqadmin.dto.RabbitExchangeInfoDTO;
import com.pedidos360.mqadmin.dto.RabbitExchangeRequestDTO;
import com.pedidos360.mqadmin.dto.RabbitQueueInfoDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.*;
import org.springframework.amqp.core.Queue;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Administración programática del clúster RabbitMQ de Pedidos360 mediante AmqpAdmin
 * y la API HTTP de RabbitMQ Management.
 */
@Service
public class RabbitAdminService {

    private static final Logger log = LoggerFactory.getLogger(RabbitAdminService.class);

    private final AmqpAdmin amqpAdmin;
    private final RestClient managementRestClient;
    private final String defaultDirectExchange;
    private final String defaultDlxExchange;

    private final Map<String, RabbitQueueInfoDTO> trackedQueues = new ConcurrentHashMap<>();
    private final Map<String, RabbitExchangeInfoDTO> trackedExchanges = new ConcurrentHashMap<>();

    public RabbitAdminService(
            AmqpAdmin amqpAdmin,
            @Value("${pedidos360.rabbitmq.default-direct-exchange:cmd.direct}") String defaultDirectExchange,
            @Value("${pedidos360.rabbitmq.default-topic-exchange:cmd.topic}") String defaultTopicExchange,
            @Value("${pedidos360.rabbitmq.default-dlx-exchange:cmd.dead.dlx}") String defaultDlxExchange,
            @Value("${pedidos360.rabbitmq.management-url:http://localhost:15672}") String managementUrl,
            @Value("${spring.rabbitmq.username:pedidos360_mq}") String rabbitUser,
            @Value("${spring.rabbitmq.password:pedidos360_mq_pass}") String rabbitPass
    ) {
        this.amqpAdmin = amqpAdmin;
        this.defaultDirectExchange = defaultDirectExchange;
        this.defaultDlxExchange = defaultDlxExchange;

        String basicAuth = Base64.getEncoder()
                .encodeToString((rabbitUser + ":" + rabbitPass).getBytes(StandardCharsets.UTF_8));
        this.managementRestClient = RestClient.builder()
                .baseUrl(managementUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Basic " + basicAuth)
                .build();

        // Sembrar topología estándar Pedidos360 para fallback si Management API no está accesible
        trackedExchanges.put(defaultDirectExchange, new RabbitExchangeInfoDTO(defaultDirectExchange, "direct", true));
        trackedExchanges.put(defaultTopicExchange, new RabbitExchangeInfoDTO(defaultTopicExchange, "topic", true));
        trackedExchanges.put(defaultDlxExchange, new RabbitExchangeInfoDTO(defaultDlxExchange, "direct", true));

        seedQueue("q.cmd.email", "q.cmd.email.dlq", defaultDirectExchange, "email.send");
        seedQueue("q.cmd.kitchen", "q.cmd.kitchen.dlq", defaultDirectExchange, "kitchen.ticket");
        seedQueue("q.cmd.invoice", "q.cmd.invoice.dlq", defaultDirectExchange, "invoice.gen");
    }

    private void seedQueue(String queueName, String dlqName, String exchangeName, String routingKey) {
        trackedQueues.put(queueName, new RabbitQueueInfoDTO(
                queueName, true, 0, 0, dlqName, exchangeName, routingKey,
                Map.of("x-dead-letter-exchange", defaultDlxExchange, "x-dead-letter-routing-key", routingKey)
        ));
        trackedQueues.put(dlqName, new RabbitQueueInfoDTO(
                dlqName, true, 0, 0, null, defaultDlxExchange, routingKey, Collections.emptyMap()
        ));
    }

    public RabbitQueueInfoDTO createQueue(QueueRequestDTO request) {
        String queueName = request.queueName().trim();
        boolean createDlq = request.createDlq() == null || request.createDlq();
        String exchangeName = (request.exchangeName() != null && !request.exchangeName().isBlank())
                ? request.exchangeName().trim()
                : defaultDirectExchange;
        String dlxName = (request.dlxExchangeName() != null && !request.dlxExchangeName().isBlank())
                ? request.dlxExchangeName().trim()
                : defaultDlxExchange;
        String routingKey = (request.routingKey() != null && !request.routingKey().isBlank())
                ? request.routingKey().trim()
                : queueName;

        DirectExchange mainExchange = new DirectExchange(exchangeName, true, false);
        amqpAdmin.declareExchange(mainExchange);
        trackedExchanges.putIfAbsent(exchangeName, new RabbitExchangeInfoDTO(exchangeName, "direct", true));

        String dlqName = null;
        Map<String, Object> args = new LinkedHashMap<>();

        if (createDlq) {
            dlqName = queueName + ".dlq";
            DirectExchange dlxExchange = new DirectExchange(dlxName, true, false);
            amqpAdmin.declareExchange(dlxExchange);
            trackedExchanges.putIfAbsent(dlxName, new RabbitExchangeInfoDTO(dlxName, "direct", true));

            Queue dlq = QueueBuilder.durable(dlqName).build();
            amqpAdmin.declareQueue(dlq);
            amqpAdmin.declareBinding(BindingBuilder.bind(dlq).to(dlxExchange).with(routingKey));

            args.put("x-dead-letter-exchange", dlxName);
            args.put("x-dead-letter-routing-key", routingKey);

            trackedQueues.put(dlqName, new RabbitQueueInfoDTO(
                    dlqName, true, 0, 0, null, dlxName, routingKey, Collections.emptyMap()
            ));
        }

        QueueBuilder builder = QueueBuilder.durable(queueName);
        args.forEach(builder::withArgument);
        Queue mainQueue = builder.build();
        amqpAdmin.declareQueue(mainQueue);
        amqpAdmin.declareBinding(BindingBuilder.bind(mainQueue).to(mainExchange).with(routingKey));

        RabbitQueueInfoDTO info = buildQueueInfoFromAmqp(queueName, dlqName, exchangeName, routingKey, args);
        trackedQueues.put(queueName, info);
        log.info("Cola RabbitMQ creada '{}' (dlq={}, exchange={}, routingKey={})", queueName, dlqName, exchangeName, routingKey);
        return info;
    }

    public List<RabbitQueueInfoDTO> listQueues() {
        try {
            List<Map<String, Object>> apiQueues = managementRestClient.get()
                    .uri("/api/queues")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (apiQueues != null) {
                List<RabbitQueueInfoDTO> result = new ArrayList<>();
                for (Map<String, Object> q : apiQueues) {
                    String name = String.valueOf(q.getOrDefault("name", ""));
                    boolean durable = Boolean.TRUE.equals(q.get("durable"));
                    long messages = ((Number) q.getOrDefault("messages", 0)).longValue();
                    int consumers = ((Number) q.getOrDefault("consumers", 0)).intValue();
                    @SuppressWarnings("unchecked")
                    Map<String, Object> arguments = q.get("arguments") instanceof Map<?, ?> m
                            ? (Map<String, Object>) m
                            : Collections.emptyMap();

                    RabbitQueueInfoDTO tracked = trackedQueues.get(name);
                    String dlqName = tracked != null ? tracked.dlqName()
                            : (arguments.get("x-dead-letter-exchange") != null ? name + ".dlq" : null);
                    String exchangeName = tracked != null ? tracked.exchangeName()
                            : (arguments.get("x-dead-letter-exchange") != null
                                ? String.valueOf(arguments.get("x-dead-letter-exchange"))
                                : defaultDirectExchange);
                    String routingKey = tracked != null ? tracked.routingKey()
                            : (arguments.get("x-dead-letter-routing-key") != null
                                ? String.valueOf(arguments.get("x-dead-letter-routing-key"))
                                : name);

                    result.add(new RabbitQueueInfoDTO(name, durable, messages, consumers, dlqName, exchangeName, routingKey, arguments));
                }
                result.sort(Comparator.comparing(RabbitQueueInfoDTO::name));
                return result;
            }
        } catch (Exception ex) {
            log.debug("Fallback a AmqpAdmin.getQueueInfo() al listar colas: {}", ex.getMessage());
        }

        List<RabbitQueueInfoDTO> fallback = new ArrayList<>();
        for (RabbitQueueInfoDTO tracked : trackedQueues.values()) {
            QueueInformation info = amqpAdmin.getQueueInfo(tracked.name());
            if (info != null) {
                fallback.add(new RabbitQueueInfoDTO(
                        tracked.name(), tracked.durable(), info.getMessageCount(), info.getConsumerCount(),
                        tracked.dlqName(), tracked.exchangeName(), tracked.routingKey(), tracked.arguments()
                ));
            }
        }
        fallback.sort(Comparator.comparing(RabbitQueueInfoDTO::name));
        return fallback;
    }

    public boolean deleteQueue(String queueName, boolean deleteDlq) {
        boolean deleted = amqpAdmin.deleteQueue(queueName);
        trackedQueues.remove(queueName);

        if (deleteDlq) {
            String dlqName = queueName + ".dlq";
            amqpAdmin.deleteQueue(dlqName);
            trackedQueues.remove(dlqName);
        }
        log.info("Cola RabbitMQ eliminada '{}' (deleteDlq={})", queueName, deleteDlq);
        return deleted;
    }

    public RabbitExchangeInfoDTO createExchange(RabbitExchangeRequestDTO request) {
        String name = request.name().trim();
        String type = request.type().trim().toLowerCase(Locale.ROOT);
        boolean durable = request.durable() == null || request.durable();

        Exchange exchange = switch (type) {
            case "direct" -> new DirectExchange(name, durable, false);
            case "topic" -> new TopicExchange(name, durable, false);
            case "fanout" -> new FanoutExchange(name, durable, false);
            case "headers" -> new HeadersExchange(name, durable, false);
            default -> throw new IllegalArgumentException(
                    "Tipo de exchange inválido '" + type + "'. Valores permitidos: direct, topic, fanout, headers.");
        };

        amqpAdmin.declareExchange(exchange);
        RabbitExchangeInfoDTO info = new RabbitExchangeInfoDTO(name, type, durable);
        trackedExchanges.put(name, info);
        log.info("Exchange RabbitMQ creado '{}' (type={}, durable={})", name, type, durable);
        return info;
    }

    public List<RabbitExchangeInfoDTO> listExchanges() {
        try {
            List<Map<String, Object>> apiExchanges = managementRestClient.get()
                    .uri("/api/exchanges")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (apiExchanges != null) {
                return apiExchanges.stream()
                        .map(e -> new RabbitExchangeInfoDTO(
                                String.valueOf(e.getOrDefault("name", "")),
                                String.valueOf(e.getOrDefault("type", "direct")),
                                Boolean.TRUE.equals(e.get("durable"))
                        ))
                        .filter(e -> !e.name().isBlank() && !e.name().startsWith("amq."))
                        .sorted(Comparator.comparing(RabbitExchangeInfoDTO::name))
                        .toList();
            }
        } catch (Exception ex) {
            log.debug("Fallback a exchanges registrados localmente: {}", ex.getMessage());
        }

        return trackedExchanges.values().stream()
                .sorted(Comparator.comparing(RabbitExchangeInfoDTO::name))
                .toList();
    }

    public boolean deleteExchange(String exchangeName) {
        boolean deleted = amqpAdmin.deleteExchange(exchangeName);
        trackedExchanges.remove(exchangeName);
        log.info("Exchange RabbitMQ eliminado '{}'", exchangeName);
        return deleted;
    }

    public List<RabbitBindingInfoDTO> listBindings() {
        try {
            List<Map<String, Object>> apiBindings = managementRestClient.get()
                    .uri("/api/bindings")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (apiBindings != null) {
                return apiBindings.stream()
                        .filter(b -> !String.valueOf(b.getOrDefault("source", "")).isBlank())
                        .map(b -> new RabbitBindingInfoDTO(
                                String.valueOf(b.getOrDefault("source", "")),
                                String.valueOf(b.getOrDefault("destination", "")),
                                String.valueOf(b.getOrDefault("routing_key", ""))
                        ))
                        .sorted(Comparator.comparing(RabbitBindingInfoDTO::sourceExchange)
                                .thenComparing(RabbitBindingInfoDTO::destinationQueue)
                                .thenComparing(RabbitBindingInfoDTO::routingKey))
                        .toList();
            }
        } catch (Exception ex) {
            log.warn("No se pudo consultar /api/bindings desde Management API: {}", ex.getMessage());
        }
        return Collections.emptyList();
    }

    public void createBinding(RabbitBindingRequestDTO request) {
        Binding binding = new Binding(
                request.queueName().trim(),
                Binding.DestinationType.QUEUE,
                request.exchangeName().trim(),
                request.routingKey().trim(),
                Collections.emptyMap()
        );
        amqpAdmin.declareBinding(binding);
        log.info("Binding RabbitMQ creado: exchange='{}' -> queue='{}' (routingKey='{}')",
                request.exchangeName(), request.queueName(), request.routingKey());
    }

    public void removeBinding(RabbitBindingRequestDTO request) {
        Binding binding = new Binding(
                request.queueName().trim(),
                Binding.DestinationType.QUEUE,
                request.exchangeName().trim(),
                request.routingKey().trim(),
                Collections.emptyMap()
        );
        amqpAdmin.removeBinding(binding);
        log.info("Binding RabbitMQ eliminado: exchange='{}' -> queue='{}' (routingKey='{}')",
                request.exchangeName(), request.queueName(), request.routingKey());
    }

    private RabbitQueueInfoDTO buildQueueInfoFromAmqp(
            String queueName,
            String dlqName,
            String exchangeName,
            String routingKey,
            Map<String, Object> args
    ) {
        long messages = 0;
        int consumers = 0;
        try {
            QueueInformation info = amqpAdmin.getQueueInfo(queueName);
            if (info != null) {
                messages = info.getMessageCount();
                consumers = info.getConsumerCount();
            }
        } catch (Exception ignored) {
        }
        return new RabbitQueueInfoDTO(queueName, true, messages, consumers, dlqName, exchangeName, routingKey, args);
    }
}
