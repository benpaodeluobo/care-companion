package com.carecompanion.service;

import com.carecompanion.common.constants.OrderStatus;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.mapper.BizOrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 抢单落库服务：从 Redis 同步队列读取并持久化到 MySQL（参照 CouponGrabCommitService）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderGrabCommitService {

    private final BizOrderMapper orderMapper;
    private final OrderGrabRedisService grabRedis;
    private final OrderMessageService orderMessageService;

    /**
     * 落库
     *
     * @param providerId
     * @param orderId
     * @return
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean commitGrab(Long providerId, Long orderId) {
        try {
//            1、查询当前订单进行校验
            BizOrder o = orderMapper.selectById(orderId);
            if (o == null) {
                log.warn("[抢单落库] 订单不存在: orderId={}", orderId);
                grabRedis.rollbackGrab(providerId, orderId);
                return false;
            }

            if (o.getProviderId() != null) {
                log.warn("[抢单落库] 订单已被抢: orderId={}, existingProviderId={}", orderId, o.getProviderId());
                grabRedis.removeSyncEntry(providerId);
                return false;
            }

            if (o.getStatus() != OrderStatus.WAIT_GRAB.getCode()) {
                log.warn("[抢单落库] 订单状态不正确: orderId={}, status={}", orderId, o.getStatus());
                grabRedis.rollbackGrab(providerId, orderId);
                return false;
            }
//            2、设置陪诊师、更改订单状态
            o.setProviderId(providerId);
            o.setStatus(OrderStatus.WAIT_SERVICE.getCode());
            o.setGrabPoolAt(null);
//            3、更改订单
            orderMapper.updateById(o);
//            4、删除对应的同步队列
            grabRedis.removeSyncEntry(providerId);
//            5、异步通知
            orderMessageService.sendOrderAssignNotification(orderId);

            log.info("[抢单落库] 成功: providerId={}, orderId={}", providerId, orderId);
            return true;

        } catch (Exception e) {
            log.error("[抢单落库] 失败: providerId={}, orderId={}, error={}",
                    providerId, orderId, e.getMessage());
            grabRedis.rollbackGrab(providerId, orderId);
            throw e;
        }
    }
}