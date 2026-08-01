package com.carecompanion.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.common.constants.OrderStatus;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.entity.*;
import com.carecompanion.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 管理端同意退款后的完整闭环：退券、关单、支付宝退款（若开启）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundExecuteService {
    /**
     * 退款失败（外部通道失败，可重试）
     */
    public static final int STATUS_REFUND_FAILED = 4;

    private final RefundRecordMapper refundMapper;
    private final BizOrderMapper orderMapper;
    private final PaymentRecordMapper paymentMapper;
    private final OrderGrabRedisService grabRedis;
    private final AlipayPayService alipayPayService;
    private final UserCouponRedeemService userCouponRedeemService;

    /**
     * 支付宝退款
     *
     * @param refundId
     * @return
     */
    @Transactional(rollbackFor = Exception.class)
    public RefundResult approveAndRefund(Long refundId) {
        // 1、校验订单
        RefundRecord r = refundMapper.selectById(refundId);
        if (r == null || (r.getStatus() != 0 && r.getStatus() != STATUS_REFUND_FAILED)) {
            throw new BusinessException("退款单状态不可处理");
        }
        BizOrder o = orderMapper.selectById(r.getOrderId());
        if (o == null || o.getPayStatus() != 1) {
            throw new BusinessException("订单未支付或已处理");
        }
        int st = o.getStatus();
        if (st != OrderStatus.WAIT_GRAB.getCode()
                && st != OrderStatus.DISPATCHING.getCode()
                && st != OrderStatus.WAIT_SERVICE.getCode()
                && st != OrderStatus.REFUNDING.getCode()) {
            throw new BusinessException("当前订单状态不允许退款（已开始服务不可退）");
        }

        //
        PaymentRecord pay = paymentMapper.selectOne(new LambdaQueryWrapper<PaymentRecord>()
                .eq(PaymentRecord::getOrderId, o.getId()).eq(PaymentRecord::getStatus, 1)
                .orderByDesc(PaymentRecord::getId).last("LIMIT 1"));
        if (pay != null && "alipay".equals(pay.getChannel())) {
            try {
                // 2、调用支付宝退款(订单号, 金额, 原因);
                alipayPayService.doRefund(o.getOrderNo(), r.getAmount(), r.getReason());
            } catch (Exception e) {
                r.setStatus(STATUS_REFUND_FAILED);
                String errMsg = "退款失败：" + e.getMessage();
                r.setAuditRemark(errMsg.length() > 255 ? errMsg.substring(0, 255) : errMsg);
                r.setUpdateTime(LocalDateTime.now());
                refundMapper.updateById(r);
                log.warn("refund failed orderId={} refundId={} err={}", o.getId(), refundId, e.getMessage());
                return RefundResult.fail("支付宝退款失败，已标记为“退款失败”，可重试");
            }
        }
        // 3、优惠券退回用户账户
        Long couponRowId = o.getUserCouponId() != null ? o.getUserCouponId() : r.getSnapshotUserCouponId();

        userCouponRedeemService.returnToWalletIfRedeemable(o, couponRowId);
        // 4、从 Redis 抢单池移除
        grabRedis.removeFromPool(o.getId());
        // 5、更新订单状态 清空陪诊师 订单状态 → 已取消，支付状态 → 已退款
        o.setGrabPoolAt(null);
        o.setProviderId(null);
        o.setStatus(OrderStatus.CANCELLED.getCode());
        o.setPayStatus(2);
        o.setCancelReason("用户退款-" + (r.getReason() == null ? "" : r.getReason()));
        o.setUserCouponId(null);
        orderMapper.updateById(o);
        // 6、退款单标记为已完成
        r.setStatus(3);
        r.setAuditRemark("已原路退回（模拟或支付宝）");
        r.setUpdateTime(LocalDateTime.now());
        refundMapper.updateById(r);
        log.info("refund completed orderId={} refundId={}", o.getId(), refundId);
        return RefundResult.ok("退款完成");
    }

    /**
     * 拒绝退款
     *
     * @param refundId
     * @param remark
     */
    @Transactional(rollbackFor = Exception.class)
    public void rejectRefund(Long refundId, String remark) {
        RefundRecord r = refundMapper.selectById(refundId);
        if (r == null || (r.getStatus() != 0 && r.getStatus() != STATUS_REFUND_FAILED)) {
            throw new BusinessException("状态错误");
        }
        // 1、恢复优惠券
        BizOrder o = orderMapper.selectById(r.getOrderId());
        if (o != null && Integer.valueOf(1).equals(o.getPayStatus()) && r.getSnapshotUserCouponId() != null) {
            userCouponRedeemService.restoreCouponAfterRefundRejected(o, r.getSnapshotUserCouponId());
            // 订单重新绑定优惠券
            o.setUserCouponId(r.getSnapshotUserCouponId());
        }
        if (o != null && o.getStatus() == OrderStatus.REFUNDING.getCode()) {
//          2、从“退款中” → 恢复成“待服务”
            o.setStatus(OrderStatus.WAIT_SERVICE.getCode());
//
            orderMapper.updateById(o);
        }
        // 3、更新退款单为 “已拒绝”
        r.setStatus(2);
        r.setAuditRemark(remark != null && remark.length() > 255 ? remark.substring(0, 255) : remark);
        r.setUpdateTime(LocalDateTime.now());
        refundMapper.updateById(r);
    }

    public static class RefundResult {
        private final boolean success;
        private final String message;

        private RefundResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }

        public static RefundResult ok(String message) {
            return new RefundResult(true, message);
        }

        public static RefundResult fail(String message) {
            return new RefundResult(false, message);
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }
    }
}
