package com.carecompanion.job;

import com.carecompanion.service.CouponGrabCommitAsyncService;
import com.carecompanion.service.CouponStockRedisService;
import com.carecompanion.service.HomeCacheService;
import com.carecompanion.service.OrderGrabCommitAsyncService;
import com.carecompanion.service.OrderService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "carecompanion.xxl-job", name = "enabled", havingValue = "true")
public class CareCompanionXxlJobHandler {

    private final OrderService orderService;
    private final HomeCacheService homeCacheService;
    private final CouponStockRedisService couponStockRedisService;
    private final CouponGrabCommitAsyncService asyncCommitService;
    private final OrderGrabCommitAsyncService orderGrabCommitAsyncService;

    /**
     * 刷新首页缓存，每天每小时执行一次
     */
    @XxlJob("refreshHomeCache")
    public void refreshHomeCache() {
        try {
            homeCacheService.refreshAllServiceCaches();
            XxlJobHelper.handleSuccess("home cache refreshed successfully");
            log.info("xxl-job home cache refreshed");
        } catch (Exception e) {
            log.warn("xxl-job refresh home cache error: {}", e.getMessage());
            XxlJobHelper.handleFail(e.getMessage());
        }
    }

    @XxlJob("testXxlJob")
    public void testXxlJob() {
        System.out.println("测试XXL-JOB正常执行");
    }

    /**
     * 超时自动派单
     */
    @XxlJob("autoAssignStaleGrab")
    public void autoAssignStaleGrab() {
        try {
            int n = 0;
//            1. 找出所有超时没人抢的订单
            for (Long id : orderService.listStaleGrabOrderIds()) {
                try {
//            2. 挨个自动派单
                    if (orderService.autoAssignGrabOrderIfStale(id)) {
                        n++;
                    }
                } catch (Exception e) {
                    log.warn("xxl-job auto-assign order {} error: {}", id, e.getMessage());
                }
            }
            XxlJobHelper.handleSuccess("assigned=" + n);
            if (n > 0) {
                log.info("xxl-job auto-assign stale grab: {}", n);
            }
        } catch (Exception e) {
            log.warn("xxl-job auto-assign error: {}", e.getMessage());
            XxlJobHelper.handleFail(e.getMessage());
        }
    }

    /**
     * 活动预热：将满足条件的优惠券同步到 Redis 中等待抢券
     */
    @XxlJob("activityPreheat")
    public void activityPreHeat() {
        try {
            couponStockRedisService.preHeat();
            XxlJobHelper.handleSuccess("coupon activity preheat success");
        } catch (Exception e) {
            log.warn("xxl-job activity preheat error: {}", e.getMessage());
            XxlJobHelper.handleFail(e.getMessage());
        }
    }

    /**
     * 抢券落库兜底：从 Redis 同步队列读取残留记录，多线程并行写入 MySQL
     * MQ 正常时队列为空，此任务几乎不工作
     */
    @XxlJob("syncGrabToDb")
    public void syncGrabToDb() {
        try {
            int n = asyncCommitService.syncAllAsync();
            XxlJobHelper.handleSuccess("synced=" + n);
            if (n > 0) {
                log.info("[抢券同步] 兜底同步 {} 条抢券记录到数据库", n);
            }
        } catch (Exception e) {
            log.error("[抢券同步] 兜底同步异常: {}", e.getMessage());
            XxlJobHelper.handleFail(e.getMessage());
        }
    }

    /**
     * 抢单落库兜底：从 Redis 同步队列读取残留记录，多线程并行写入 MySQL
     */
    @XxlJob("syncOrderGrabToDb")
    public void syncOrderGrabToDb() {
        try {
            int n = orderGrabCommitAsyncService.syncAllAsync();
            XxlJobHelper.handleSuccess("synced=" + n);
            if (n > 0) {
                log.info("[抢单同步] 兜底同步 {} 条抢单记录到数据库", n);
            }
        } catch (Exception e) {
            log.error("[抢单同步] 兜底同步异常: {}", e.getMessage());
            XxlJobHelper.handleFail(e.getMessage());
        }
    }
}