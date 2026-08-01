package com.carecompanion.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 抢券异步落库服务：使用线程池实现10-20线程并行落库
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponGrabCommitAsyncService {

    private final CouponGrabCommitService commitService;
    private final CouponStockRedisService stockRedis;

    @Value("${carecompanion.coupon.grab.thread-pool.core-size:10}")
    private int corePoolSize;

    @Value("${carecompanion.coupon.grab.thread-pool.max-size:20}")
    private int maxPoolSize;

    private ThreadPoolTaskExecutor executor;

    @PostConstruct
    public void init() {
        executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(2000);
        executor.setThreadNamePrefix("coupon-grab-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        log.info("[抢券异步落库] 线程池初始化完成: coreSize={}, maxSize={}", corePoolSize, maxPoolSize);
    }

    /**
     * 异步并行落库所有待同步记录
     * @return 成功落库的数量
     */
    public int syncAllAsync() {
        Map<Object, Object> entries = stockRedis.getSyncEntries();
        if (entries.isEmpty()) {
            return 0;
        }

        int total = entries.size();
        CountDownLatch latch = new CountDownLatch(total);
        AtomicInteger successCount = new AtomicInteger(0);

        for (Map.Entry<Object, Object> entry : entries.entrySet()) {
            Long userId = Long.valueOf(String.valueOf(entry.getKey()));
            Long couponId = Long.valueOf(String.valueOf(entry.getValue()));

            executor.execute(() -> {
                try {
                    if (commitService.commitGrab(userId, couponId)) {
                        successCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    log.error("[抢券异步落库] 处理失败: userId={}, couponId={}, error={}", userId, couponId, e.getMessage());
                } finally {
                    latch.countDown();
                }
            });
        }

        try {
            boolean completed = latch.await(30, TimeUnit.SECONDS);
            if (!completed) {
                log.warn("[抢券异步落库] 部分任务超时未完成");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("[抢券异步落库] 等待被中断");
        }

        int success = successCount.get();
        log.info("[抢券异步落库] 批量同步完成: 总数={}, 成功={}, 失败={}", 
                total, success, total - success);
        return success;
    }

    /**
     * 关闭线程池
     */
    public void shutdown() {
        if (executor != null) {
            executor.shutdown();
        }
    }
}
