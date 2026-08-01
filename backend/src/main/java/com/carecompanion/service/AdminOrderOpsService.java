package com.carecompanion.service;

import cn.hutool.json.JSONUtil;
import com.carecompanion.common.constants.OrderStatus;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.ServiceType;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.ServiceTypeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;


/**
 * 订单操作
 */
@Service
@RequiredArgsConstructor
public class AdminOrderOpsService {

    private final BizOrderMapper orderMapper;
    private final OrderGrabRedisService grabRedis;
    private final SystemConfigService configService;
    private final ServiceTypeMapper serviceTypeMapper;

    @Transactional(rollbackFor = Exception.class)
    public void pushToGrabPool(Long orderId) {
        BizOrder o = orderMapper.selectById(orderId);
        if (o == null) throw new BusinessException("订单不存在");
        if (o.getStatus() != OrderStatus.WAIT_GRAB.getCode()) {
            throw new BusinessException("仅待抢单订单可入池");
        }
        o.setStatus(OrderStatus.DISPATCHING.getCode());
        o.setGrabPoolAt(LocalDateTime.now());
        orderMapper.updateById(o);
        int hours = configService.getInt("grab_auto_assign_hours", 2);
        int ttlMin = Math.max(30, hours * 60 + 30);
        if (o.getServiceTypeId() != null) {
            ServiceType st = serviceTypeMapper.selectById(o.getServiceTypeId());
            if (st != null) {
                o.setServiceTypeName(st.getName());
            }
        }
        grabRedis.addToPool(orderId, JSONUtil.toJsonStr(o));
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateOrderStatus(Long orderId, int status) {
        BizOrder o = orderMapper.selectById(orderId);
        if (o == null) throw new BusinessException("订单不存在");
        o.setStatus(status);
        orderMapper.updateById(o);
    }
}
