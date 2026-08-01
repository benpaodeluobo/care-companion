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

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderGrabCommitAsyncService {

    private final OrderGrabCommitService commitService;
    private final OrderGrabRedisService grabRedis;

    @Value("${carecompanion.order.grab.thread-pool.core-size:10}")
    private int corePoolSize;

    @Value("${carecompanion.order.grab.thread-pool.max-size:20}")
    private int maxPoolSize;

    private ThreadPoolTaskExecutor executor;

    @PostConstruct
    public void init() {
        executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(2000);//队列容量
        executor.setThreadNamePrefix("order-grab-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        log.info("[抢单异步落库] 线程池初始化完成: coreSize={}, maxSize={}", corePoolSize, maxPoolSize);
    }

    public int syncAllAsync() {
        Map<Object, Object> entries = grabRedis.getSyncEntries();
        if (entries.isEmpty()) {
            return 0;
        }

        int total = entries.size();
        CountDownLatch latch = new CountDownLatch(total);
        AtomicInteger successCount = new AtomicInteger(0);

        for (Map.Entry<Object, Object> entry : entries.entrySet()) {
            Long providerId = Long.valueOf(String.valueOf(entry.getKey()));
            Long orderId = Long.valueOf(String.valueOf(entry.getValue()));

            executor.execute(() -> {
                try {
                    if (commitService.commitGrab(providerId, orderId)) {
                        successCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    log.error("[抢单异步落库] 处理失败: providerId={}, orderId={}, error={}",
                            providerId, orderId, e.getMessage());
                } finally {
                    latch.countDown();
                }
            });
        }

        try {
            boolean completed = latch.await(30, TimeUnit.SECONDS);
            if (!completed) {
                log.warn("[抢单异步落库] 部分任务超时未完成");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("[抢单异步落库] 等待被中断");
        }

        int success = successCount.get();
        log.info("[抢单异步落库] 批量同步完成: 总数={}, 成功={}, 失败={}",
                total, success, total - success);
        return success;
    }

    public void shutdown() {
        if (executor != null) {
            executor.shutdown();
        }
    }
}