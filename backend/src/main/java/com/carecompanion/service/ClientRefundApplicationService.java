package com.carecompanion.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.common.constants.OrderStatus;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.RefundRecord;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.RefundRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * C 端退款申请：写入退款单并解绑订单上的优惠券（券退回未使用）；拒绝退款时在 {@link RefundExecuteService#rejectRefund} 中按快照恢复。
 * 当订单状态为抢单中或派单中时，直接调用退款逻辑，无需管理员审核。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClientRefundApplicationService {

    private final BizOrderMapper orderMapper;
    private final RefundRecordMapper refundMapper;
    private final UserCouponRedeemService userCouponRedeemService;
    private final RefundExecuteService refundExecuteService;

    /**
     * 申请退款
     *
     * @param userId  用户ID
     * @param orderId 订单ID
     * @param reason  申请退款原因
     */
    @Transactional(rollbackFor = Exception.class)
    public void apply(Long userId, Long orderId, String reason) {
        BizOrder o = orderMapper.selectById(orderId);
        if (o == null || !o.getUserId().equals(userId)) {
            throw new BusinessException("订单不存在");
        }
        if (o.getPayStatus() != 1) {
            throw new BusinessException("未支付订单无需退款");
        }
        if (o.getStatus() == OrderStatus.IN_SERVICE.getCode() || o.getStatus() == OrderStatus.COMPLETED.getCode()) {
            throw new BusinessException("服务中或已完成请联系客服");
        }
        long pending = refundMapper.selectCount(new LambdaQueryWrapper<RefundRecord>()
                .eq(RefundRecord::getOrderId, o.getId()).eq(RefundRecord::getStatus, 0));
        if (pending > 0) {
            throw new BusinessException("该订单已有退款申请");
        }

        int currentStatus = o.getStatus();
        // 1、抢单中(1)或派单中(2)状态，用户申请退款直接走支付宝退款，无需管理员审核
        if (currentStatus == OrderStatus.WAIT_GRAB.getCode() || currentStatus == OrderStatus.DISPATCHING.getCode()) {
            log.info("订单状态为抢单中或派单中，用户直接申请退款，orderId={}，直接执行退款", orderId);
            // 先创建退款记录（状态为0待处理），然后直接调用退款执行
            Long snapshotCouponId = o.getUserCouponId();
            //退款记录
            RefundRecord r = new RefundRecord();
            r.setOrderId(o.getId());
            r.setSnapshotUserCouponId(snapshotCouponId);
            r.setAmount(o.getPayAmount());
            r.setReason(reason == null ? "" : reason);
            r.setStatus(0);
            refundMapper.insert(r);
            // 直接调用退款执行，跳过管理员审核
            refundExecuteService.approveAndRefund(r.getId());
            return;
        }
        // 2、接单后让管理员审核
        // 3、解绑优惠券
        Long snapshotCouponId = o.getUserCouponId();
        userCouponRedeemService.releaseCouponAfterRefundApply(o);
        //4、更新订单信息
        // ②. 清除优惠卷ID
        o.setUserCouponId(null);
        // ③. 更新取消原因
        o.setCancelReason(reason == null ? "" : reason);
        // ④.订单状态改为退款中
        o.setStatus(OrderStatus.REFUNDING.getCode());
        orderMapper.updateById(o);
        //5、创建退款记录
        RefundRecord r = new RefundRecord();
        r.setOrderId(o.getId());
        r.setSnapshotUserCouponId(snapshotCouponId);
        r.setAmount(o.getPayAmount());
        r.setReason(reason == null ? "" : reason);
        r.setStatus(0);
        refundMapper.insert(r);
    }
}