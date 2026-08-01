package com.carecompanion.service;

import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.mq.RabbitMqCouponConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 抢券服务：Redis 元信息校验 + Lua 原子抢券 + MQ 异步落库
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponGrabService {

    private final CouponStockRedisService stockRedis;
    private final RabbitMqCouponConfig rabbitMqCouponConfig;

    /**
     * 抢券方法
     *
     * @param userId   用户ID
     * @param couponId 优惠券ID
     * @return 抢券结果
     */
    public void grab(Long userId, Long couponId) {
        // 1、从 Redis 缓存读取优惠券详情
        Map<Object, Object> meta = stockRedis.getMeta(couponId);
        if (meta.isEmpty()) {
            throw new BusinessException("优惠券不可抢");
        }
        // 2、校验优惠券是否可抢
        if (!"1".equals(String.valueOf(meta.get("status")))) {
            throw new BusinessException("优惠券不可抢");
        }
        // 3、校验优惠券是否在活动时间内
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startTime = LocalDateTime.parse(String.valueOf(meta.get("startTime")));
        LocalDateTime endTime = LocalDateTime.parse(String.valueOf(meta.get("endTime")));
        if (now.isBefore(startTime) || now.isAfter(endTime)) {
            throw new BusinessException("不在活动时间内");
        }
        // 4、抢卷
        int r = stockRedis.tryGrab(userId, couponId);
        // 5、校验抢券结果
        if (r == -1) {
            throw new BusinessException("您已抢过该券");
        }
        if (r == -2 || r == -4) {
            stockRedis.preloadStock(couponId);
            throw new BusinessException("已抢光");
        }
        if (r == -3) {
            throw new BusinessException("抢券失败");
        }
        if (r == -5) {
            stockRedis.preloadStock(couponId);
            r = stockRedis.tryGrab(userId, couponId);
            if (r <= 0) {
                throw new BusinessException("抢券失败，请重试");
            }
        }

        log.info("[抢券] 成功: userId={}, couponId={}", userId, couponId);
        //6、异步落库
        rabbitMqCouponConfig.sendGrabCommit(userId, couponId);
    }
}
