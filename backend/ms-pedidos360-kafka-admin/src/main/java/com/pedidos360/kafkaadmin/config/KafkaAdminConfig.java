package com.pedidos360.kafkaadmin.config;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.apache.kafka.common.errors.TopicExistsException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Configura KafkaAdmin y garantiza al iniciar la creación idempotente de los tópicos base:
 * - orders.events (cleanup.policy=delete, 3 particiones, 3 réplicas) + orders.events.DLT
 * - audit.timeline (cleanup.policy=compact,delete, 3 particiones, 3 réplicas) + audit.timeline.DLT
 */
@Configuration
public class KafkaAdminConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaAdminConfig.class);

    @Value("${spring.kafka.bootstrap-servers:localhost:9092,localhost:9093,localhost:9094}")
    private String bootstrapServers;

    @Value("${pedidos360.kafka.default-partitions:3}")
    private int defaultPartitions;

    @Value("${pedidos360.kafka.replication-factor:3}")
    private short replicationFactor;

    @Value("${pedidos360.kafka.topics.orders-events:orders.events}")
    private String ordersEventsTopic;

    @Value("${pedidos360.kafka.topics.orders-events-dlt:orders.events.DLT}")
    private String ordersEventsDltTopic;

    @Value("${pedidos360.kafka.topics.orders-retention-ms:604800000}")
    private String ordersRetentionMs;

    @Value("${pedidos360.kafka.topics.audit-timeline:audit.timeline}")
    private String auditTimelineTopic;

    @Value("${pedidos360.kafka.topics.audit-timeline-dlt:audit.timeline.DLT}")
    private String auditTimelineDltTopic;

    @Value("${pedidos360.kafka.topics.audit-retention-ms:2592000000}")
    private String auditRetentionMs;

    @Bean
    public KafkaAdmin kafkaAdmin() {
        Map<String, Object> configs = new HashMap<>();
        configs.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        KafkaAdmin admin = new KafkaAdmin(configs);
        admin.setFatalIfBrokerNotAvailable(false);
        return admin;
    }

    @Bean
    public NewTopic ordersEventsTopic() {
        return TopicBuilder.name(ordersEventsTopic)
                .partitions(defaultPartitions)
                .replicas(replicationFactor)
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.RETENTION_MS_CONFIG, ordersRetentionMs)
                .build();
    }

    @Bean
    public NewTopic ordersEventsDltTopic() {
        return TopicBuilder.name(ordersEventsDltTopic)
                .partitions(defaultPartitions)
                .replicas(replicationFactor)
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.RETENTION_MS_CONFIG, ordersRetentionMs)
                .build();
    }

    @Bean
    public NewTopic auditTimelineTopic() {
        return TopicBuilder.name(auditTimelineTopic)
                .partitions(defaultPartitions)
                .replicas(replicationFactor)
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, "compact,delete")
                .config(TopicConfig.RETENTION_MS_CONFIG, auditRetentionMs)
                .build();
    }

    @Bean
    public NewTopic auditTimelineDltTopic() {
        return TopicBuilder.name(auditTimelineDltTopic)
                .partitions(defaultPartitions)
                .replicas(replicationFactor)
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.RETENTION_MS_CONFIG, auditRetentionMs)
                .build();
    }

    @Bean
    public ApplicationRunner bootstrapKafkaTopicsRunner(KafkaAdmin kafkaAdmin) {
        return args -> {
            List<NewTopic> requiredTopics = List.of(
                    ordersEventsTopic(),
                    ordersEventsDltTopic(),
                    auditTimelineTopic(),
                    auditTimelineDltTopic()
            );

            try (AdminClient client = AdminClient.create(kafkaAdmin.getConfigurationProperties())) {
                Set<String> existing = client.listTopics().names().get(10, TimeUnit.SECONDS);
                List<NewTopic> missing = requiredTopics.stream()
                        .filter(t -> !existing.contains(t.name()))
                        .toList();

                if (!missing.isEmpty()) {
                    try {
                        client.createTopics(missing).all().get(10, TimeUnit.SECONDS);
                        log.info("[KAFKA-BOOTSTRAP] Tópicos base creados exitosamente: {}",
                                missing.stream().map(NewTopic::name).toList());
                    } catch (ExecutionException ex) {
                        if (ex.getCause() instanceof TopicExistsException) {
                            log.info("[KAFKA-BOOTSTRAP] Tópicos base ya existían en el clúster.");
                        } else {
                            log.warn("[KAFKA-BOOTSTRAP] Error parcial creando tópicos base: {}", ex.getMessage());
                        }
                    }
                } else {
                    log.info("[KAFKA-BOOTSTRAP] Todos los tópicos base ya están presentes: orders.events, orders.events.DLT, audit.timeline, audit.timeline.DLT.");
                }
            } catch (Exception ex) {
                log.warn("[KAFKA-BOOTSTRAP] No se pudo conectar a Kafka en el arranque ({}). Se reintentará vía API/KafkaAdmin.", ex.getMessage());
            }
        };
    }
}
