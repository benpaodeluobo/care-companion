package com.carecompanion.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.carecompanion.entity.Coupon;
import com.carecompanion.entity.UserCoupon;
import com.carecompanion.mapper.CouponMapper;
import com.carecompanion.mapper.UserCouponMapper;
import com.carecompanion.mq.RabbitMqCouponConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 抢券落库服务：从 Redis 同步队列读取并持久化到 MySQL
 */
@Slf4j
@Service
public class CouponGrabCommitService {

    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;
    private final CouponStockRedisService stockRedis;
    private final RabbitMqCouponConfig rabbitMqCouponConfig;

    public CouponGrabCommitService(CouponMapper couponMapper,
                                   UserCouponMapper userCouponMapper,
                                   CouponStockRedisService stockRedis,
                                   @Lazy RabbitMqCouponConfig rabbitMqCouponConfig) {
        this.couponMapper = couponMapper;
        this.userCouponMapper = userCouponMapper;
        this.stockRedis = stockRedis;
        this.rabbitMqCouponConfig = rabbitMqCouponConfig;
    }

    /**
     * 抢券落库
     *
     * @param userId
     * @param couponId
     * @return
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean commitGrab(Long userId, Long couponId) {
        try {
//            1、查找优惠卷
            Coupon c = couponMapper.selectById(couponId);
            if (c == null) {
                log.warn("[抢券落库] 优惠券不存在: couponId={}", couponId);
                stockRedis.rollbackGrab(userId, couponId);
                return false;
            }
//            2、插入用户ID、优惠卷ID
            UserCoupon uc = new UserCoupon();
            uc.setUserId(userId);
            uc.setCouponId(couponId);
            uc.setStatus(0);
            userCouponMapper.insert(uc);
//            3、更新优惠卷库库存
            couponMapper.update(null, new LambdaUpdateWrapper<Coupon>()
                    .eq(Coupon::getId, couponId)
                    .gt(Coupon::getRemainCount, 0)
                    .setSql("remain_count = remain_count - 1"));
//            4\删除redis内对应同步队列数据
            stockRedis.removeSyncEntry(userId);

            log.info("[抢券落库] 成功: userId={}, couponId={}", userId, couponId);
//          5\抢券成功记录
            rabbitMqCouponConfig.sendGrabResult(userId, couponId, true, "抢券成功");

            return true;

        } catch (DuplicateKeyException e) {
            log.warn("[抢券落库] 用户已拥有该券，清理队列: userId={}, couponId={}", userId, couponId);
            stockRedis.removeSyncEntry(userId);
            return false;
        } catch (Exception e) {
            log.error("[抢券落库] 失败: userId={}, couponId={}, error={}", userId, couponId, e.getMessage());
            stockRedis.rollbackGrab(userId, couponId);
            throw e;
        }
    }
}
