package com.carecompanion.mq;

import com.carecompanion.service.CouponGrabCommitService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.handler.annotation.Header;

/**
 * 抢券消息队列配置：异步落库 + 抢券结果通知
 */
@Slf4j
@Configuration
@EnableRabbit
@RequiredArgsConstructor
public class RabbitMqCouponConfig {
    // 抢券消息队列配置
    public static final String EXCHANGE = "coupon.exchange";
    public static final String QUEUE_GRAB_RESULT = "coupon.grab.result";
    public static final String QUEUE_GRAB_COMMIT = "coupon.grab.commit";

    private final RabbitTemplate rabbitTemplate;
    private final CouponGrabCommitService commitService;

    @Bean
    public Declarables couponMqDeclarables() {
        // topic交换机，持久化
        TopicExchange ex = new TopicExchange(EXCHANGE, true, false);
        // 抢券结果队列，持久化
        Queue resultQueue = new Queue(QUEUE_GRAB_RESULT, true);
        // 抢券落库队列，持久化
        Queue commitQueue = new Queue(QUEUE_GRAB_COMMIT, true);

        Binding resultBinding = BindingBuilder.bind(resultQueue).to(ex).with("coupon.grab.result");// 抢券结果队列绑定到topic机，路由键为coupon.grab.result
        Binding commitBinding = BindingBuilder.bind(commitQueue).to(ex).with("coupon.grab.commit");// 抢券落库队列绑定到topic机，路由键为coupon.grab.commit
        return new Declarables(ex, resultQueue, commitQueue, resultBinding, commitBinding);
    }

    /**
     * 抢卷结果记录
     *
     * @param userId
     * @param couponId
     * @param success
     * @param message
     */
    public void sendGrabResult(Long userId, Long couponId, boolean success, String message) {
        String payload = String.format("%d|%d|%b|%s", userId, couponId, success, message);
        rabbitTemplate.convertAndSend(EXCHANGE, "coupon.grab.result", payload);
        log.debug("[抢券MQ] 发送抢券结果: userId={}, couponId={}, success={}", userId, couponId, success);
    }

    /**
     * 异步落库抢卷
     *
     * @param userId
     * @param couponId
     */
    public void sendGrabCommit(Long userId, Long couponId) {
        String payload = userId + "|" + couponId;
        rabbitTemplate.convertAndSend(EXCHANGE, "coupon.grab.commit", payload);// "coupon.exchange"
        log.debug("[抢券MQ] 发送落库消息: userId={}, couponId={}", userId, couponId);
    }


    /**
     * 抢卷落库MQ监听
     *
     * @param body
     */
    @RabbitListener(queues = QUEUE_GRAB_COMMIT, concurrency = "10-20")//线程10-20
    public void onGrabCommit(String body) {
        try {
            String[] parts = body.split("\\|");
            Long userId = Long.parseLong(parts[0]);
            Long couponId = Long.parseLong(parts[1]);
            commitService.commitGrab(userId, couponId);
        } catch (Exception e) {
            log.error("[抢券MQ] 落库消费失败: body={}, error={}", body, e.getMessage());
            throw e;
        }
    }

    /**
     * 抢卷结果统一打印日志
     * @param body
     * @param routingKey
     */
    @RabbitListener(queues = QUEUE_GRAB_RESULT, concurrency = "5-7")
    public void onGrabResult(String body,
                             @Header(value = AmqpHeaders.RECEIVED_ROUTING_KEY, required = false) String routingKey) {
        try {
            String[] parts = body.split("\\|", 4);
            Long userId = Long.parseLong(parts[0]);
            Long couponId = Long.parseLong(parts[1]);
            boolean success = Boolean.parseBoolean(parts[2]);
            String message = parts.length > 3 ? parts[3] : "";

            if (success) {
                log.info("[抢券MQ] 用户 {} 成功抢到优惠券 {}", userId, couponId);
            } else {
                log.info("[抢券MQ] 用户 {} 抢券失败 {}: {}", userId, couponId, message);
            }

        } catch (Exception e) {
            log.error("[抢券MQ] 处理抢券结果失败: body={}, error={}", body, e.getMessage());
        }
    }
}
