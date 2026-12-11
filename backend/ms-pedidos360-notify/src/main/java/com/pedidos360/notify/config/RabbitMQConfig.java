package com.pedidos360.notify.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topología RabbitMQ exacta de Pedidos360:
 * - Exchanges: cmd.direct (Direct), cmd.topic (Topic), cmd.dead.dlx (Direct)
 * - 3 Colas principales + 3 DLQs vinculadas a cmd.dead.dlx:
 *   1) q.cmd.email   -> q.cmd.email.dlq   (email.send en cmd.direct, email.* [+ email.*.*] en cmd.topic, email.send en cmd.dead.dlx)
 *   2) q.cmd.kitchen -> q.cmd.kitchen.dlq (kitchen.ticket en cmd.direct, kitchen.# en cmd.topic, kitchen.ticket en cmd.dead.dlx)
 *   3) q.cmd.invoice -> q.cmd.invoice.dlq (invoice.gen en cmd.direct, invoice.* [+ invoice.*.*] en cmd.topic, invoice.gen en cmd.dead.dlx)
 */
@Configuration
public class RabbitMQConfig {

    @Value("${pedidos360.rabbitmq.exchanges.direct:cmd.direct}")
    private String cmdDirectName;

    @Value("${pedidos360.rabbitmq.exchanges.topic:cmd.topic}")
    private String cmdTopicName;

    @Value("${pedidos360.rabbitmq.exchanges.dlx:cmd.dead.dlx}")
    private String cmdDeadDlxName;

    @Value("${pedidos360.rabbitmq.queues.email:q.cmd.email}")
    private String emailQueueName;

    @Value("${pedidos360.rabbitmq.queues.email-dlq:q.cmd.email.dlq}")
    private String emailDlqName;

    @Value("${pedidos360.rabbitmq.queues.kitchen:q.cmd.kitchen}")
    private String kitchenQueueName;

    @Value("${pedidos360.rabbitmq.queues.kitchen-dlq:q.cmd.kitchen.dlq}")
    private String kitchenDlqName;

    @Value("${pedidos360.rabbitmq.queues.invoice:q.cmd.invoice}")
    private String invoiceQueueName;

    @Value("${pedidos360.rabbitmq.queues.invoice-dlq:q.cmd.invoice.dlq}")
    private String invoiceDlqName;

    // -------------------------------------------------------------------------
    // Exchanges
    // -------------------------------------------------------------------------
    @Bean
    public DirectExchange cmdDirectExchange() {
        return new DirectExchange(cmdDirectName, true, false);
    }

    @Bean
    public TopicExchange cmdTopicExchange() {
        return new TopicExchange(cmdTopicName, true, false);
    }

    @Bean
    public DirectExchange cmdDeadDlxExchange() {
        return new DirectExchange(cmdDeadDlxName, true, false);
    }

    // -------------------------------------------------------------------------
    // Colas DLQ (Durables)
    // -------------------------------------------------------------------------
    @Bean
    public Queue emailDlq() {
        return QueueBuilder.durable(emailDlqName).build();
    }

    @Bean
    public Queue kitchenDlq() {
        return QueueBuilder.durable(kitchenDlqName).build();
    }

    @Bean
    public Queue invoiceDlq() {
        return QueueBuilder.durable(invoiceDlqName).build();
    }

    // -------------------------------------------------------------------------
    // Colas Principales (Durables + x-dead-letter-exchange: cmd.dead.dlx)
    // -------------------------------------------------------------------------
    @Bean
    public Queue emailQueue() {
        return QueueBuilder.durable(emailQueueName)
                .withArgument("x-dead-letter-exchange", cmdDeadDlxName)
                .withArgument("x-dead-letter-routing-key", "email.send")
                .build();
    }

    @Bean
    public Queue kitchenQueue() {
        return QueueBuilder.durable(kitchenQueueName)
                .withArgument("x-dead-letter-exchange", cmdDeadDlxName)
                .withArgument("x-dead-letter-routing-key", "kitchen.ticket")
                .build();
    }

    @Bean
    public Queue invoiceQueue() {
        return QueueBuilder.durable(invoiceQueueName)
                .withArgument("x-dead-letter-exchange", cmdDeadDlxName)
                .withArgument("x-dead-letter-routing-key", "invoice.gen")
                .build();
    }

    // -------------------------------------------------------------------------
    // Bindings: q.cmd.email & q.cmd.email.dlq
    // -------------------------------------------------------------------------
    @Bean
    public Binding bindEmailDirect() {
        return BindingBuilder.bind(emailQueue()).to(cmdDirectExchange()).with("email.send");
    }

    @Bean
    public Binding bindEmailTopic() {
        return BindingBuilder.bind(emailQueue()).to(cmdTopicExchange()).with("email.*");
    }

    @Bean
    public Binding bindEmailTopicDeep() {
        return BindingBuilder.bind(emailQueue()).to(cmdTopicExchange()).with("email.*.*");
    }

    @Bean
    public Binding bindEmailDlq() {
        return BindingBuilder.bind(emailDlq()).to(cmdDeadDlxExchange()).with("email.send");
    }

    // -------------------------------------------------------------------------
    // Bindings: q.cmd.kitchen & q.cmd.kitchen.dlq
    // -------------------------------------------------------------------------
    @Bean
    public Binding bindKitchenDirect() {
        return BindingBuilder.bind(kitchenQueue()).to(cmdDirectExchange()).with("kitchen.ticket");
    }

    @Bean
    public Binding bindKitchenTopic() {
        return BindingBuilder.bind(kitchenQueue()).to(cmdTopicExchange()).with("kitchen.#");
    }

    @Bean
    public Binding bindKitchenDlq() {
        return BindingBuilder.bind(kitchenDlq()).to(cmdDeadDlxExchange()).with("kitchen.ticket");
    }

    // -------------------------------------------------------------------------
    // Bindings: q.cmd.invoice & q.cmd.invoice.dlq
    // -------------------------------------------------------------------------
    @Bean
    public Binding bindInvoiceDirect() {
        return BindingBuilder.bind(invoiceQueue()).to(cmdDirectExchange()).with("invoice.gen");
    }

    @Bean
    public Binding bindInvoiceTopic() {
        return BindingBuilder.bind(invoiceQueue()).to(cmdTopicExchange()).with("invoice.*");
    }

    @Bean
    public Binding bindInvoiceTopicDeep() {
        return BindingBuilder.bind(invoiceQueue()).to(cmdTopicExchange()).with("invoice.*.*");
    }

    @Bean
    public Binding bindInvoiceDlq() {
        return BindingBuilder.bind(invoiceDlq()).to(cmdDeadDlxExchange()).with("invoice.gen");
    }

    // -------------------------------------------------------------------------
    // RabbitTemplate JSON (para pruebas controladas desde /api/notify/test)
    // -------------------------------------------------------------------------
    @Bean
    public MessageConverter jackson2JsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        return template;
    }
}
