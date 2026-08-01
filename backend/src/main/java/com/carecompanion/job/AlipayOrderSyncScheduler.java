package com.carecompanion.job;

import com.carecompanion.entity.BizOrder;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.service.AlipayPayService;
import com.carecompanion.service.OrderService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class AlipayOrderSyncScheduler {

    private final AlipayPayService alipayPayService;
    private final BizOrderMapper orderMapper;
    private final OrderService orderService;

    @Scheduled(cron = "0 */5 * * * ?")
    public void syncAlipayOrderStatus() {
        int successCount = 0;
        int failCount = 0;
        int skipCount = 0;

        try {
            if (!alipayPayService.isEnabled()) {
                log.debug("Alipay is disabled, skip order sync");
                return;
            }

            LocalDateTime now = LocalDateTime.now();
            LocalDateTime minCreateTime = now.minusMinutes(1);
            LocalDateTime maxCreateTime = now.minusHours(24);

            List<BizOrder> pendingOrders = orderMapper.selectList(new LambdaQueryWrapper<BizOrder>()
                    .eq(BizOrder::getPayStatus, 0)
                    .eq(BizOrder::getStatus, 0)
                    .lt(BizOrder::getCreateTime, minCreateTime)
                    .gt(BizOrder::getCreateTime, maxCreateTime));

            log.info("Starting Alipay order sync, pending orders count: {}", pendingOrders.size());

            for (BizOrder order : pendingOrders) {
                try {
                    String alipayStatus = alipayPayService.queryOrderStatus(order.getOrderNo());

                    if (alipayStatus == null) {
                        skipCount++;
                        continue;
                    }

                    if ("TRADE_SUCCESS".equals(alipayStatus) || "TRADE_FINISHED".equals(alipayStatus)) {
                        orderService.paySuccess(order.getId(), order.getUserId(), false);
                        successCount++;
                        log.info("Order {} Alipay payment success, local status updated", order.getOrderNo());
                    } else {
                        skipCount++;
                    }
                } catch (Exception e) {
                    failCount++;
                    log.error("Sync order {} status failed: {}", order.getOrderNo(), e.getMessage());
                }
            }

            log.info("Alipay order sync completed: success={}, fail={}, skip={}", successCount, failCount, skipCount);

        } catch (Exception e) {
            log.error("Alipay order sync job exception", e);
        }
    }
}