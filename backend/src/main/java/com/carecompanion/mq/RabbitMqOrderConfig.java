package com.carecompanion.mq;

import com.carecompanion.service.OrderGrabCommitService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.handler.annotation.Header;

/**
 * 订单消息队列配置：异步订单日志 + 抢单异步落库（多线程消费）
 */
@Slf4j
@Configuration
@EnableRabbit
@RequiredArgsConstructor
@ConditionalOnProperty(name = "carecompanion.rabbitmq-listener", havingValue = "true")
public class RabbitMqOrderConfig {

    public static final String EXCHANGE = "order.exchange";

    public static final String QUEUE_PLATFORM_LOG = "order.platform.log";

    public static final String QUEUE_GRAB_COMMIT = "order.grab.commit";

    private final RabbitTemplate rabbitTemplate;
    private final OrderGrabCommitService commitService;

    /**
     * 订单消息队列配置
     */
    @Bean
    public Declarables orderMqDeclarables() {
        // 交换机：order.exchange 交换机类型：topic 交换机持久化：true
        TopicExchange ex = new TopicExchange(EXCHANGE, true, false);
        // 订单日志队列：order.platform.log 队列持久化：true
        Queue platformLogQueue = new Queue(QUEUE_PLATFORM_LOG, true);
        // 抢单落库队列：order.grab.commit 队列持久化：true
        Queue commitQueue = new Queue(QUEUE_GRAB_COMMIT, true);
        // 订单日志队列绑定到交换机，路由键：order.#  绑定order.exchange
        Binding platformLogBinding = BindingBuilder.bind(platformLogQueue).to(ex).with("order.#");
        // 抢单落库队列绑定到交换机，路由键：order.grab.commit   绑定order.exchange
        Binding commitBinding = BindingBuilder.bind(commitQueue).to(ex).with("order.grab.commit");
        // 返回所有声明的组件
        return new Declarables(ex, platformLogQueue, commitQueue, platformLogBinding, commitBinding);
    }

    /**
     * 发送抢单落库消息
     */
    public void sendGrabCommit(Long providerId, Long orderId) {
        String message = providerId + "|" + orderId;
        rabbitTemplate.convertAndSend(EXCHANGE, "order.grab.commit", message);
        log.debug("[订单MQ] 发送抢单落库消息: providerId={}, orderId={}", providerId, orderId);
    }

    /**
     * 监听抢单落库队列，多线程消费（10-20个线程）
     */
    @RabbitListener(queues = QUEUE_GRAB_COMMIT, concurrency = "10-20")
    public void onGrabCommit(String body) {
        try {
//            1、解析陪诊师ID、订单ID
            String[] parts = body.split("\\|");
            Long providerId = Long.parseLong(parts[0]);
            Long orderId = Long.parseLong(parts[1]);
//            2、落库
            boolean success = commitService.commitGrab(providerId, orderId);

            if (success) {
                log.info("[订单MQ] 抢单落库成功: providerId={}, orderId={}", providerId, orderId);
            } else {
                log.warn("[订单MQ] 抢单落库失败（已回滚Redis）: providerId={}, orderId={}", providerId, orderId);
            }

        } catch (Exception e) {
            log.error("[订单MQ] 抢单落库异常: body={}, error={}", body, e.getMessage());
            throw e;
        }
    }

    /**
     * 监听订单日志队列，路由键：order.#
     *
     * @param body
     * @param routingKey
     */
    @RabbitListener(queues = QUEUE_PLATFORM_LOG)
    public void onOrderEvent(String body,
                             @Header(value = AmqpHeaders.RECEIVED_ROUTING_KEY, required = false) String routingKey) {


        log.info("[订单MQ] routing={} payload={}", routingKey, body);
    }
}
