package com.carecompanion.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.Coupon;
import com.carecompanion.entity.UserCoupon;
import com.carecompanion.mapper.CouponMapper;
import com.carecompanion.mapper.UserCouponMapper;
import com.carecompanion.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;


@Slf4j
@Service
@RequiredArgsConstructor
public class UserCouponRedeemService {

    private final UserCouponMapper userCouponMapper;
    private final CouponMapper couponMapper;

    /**
     * 锁定优惠卷 1单1用
     *
     * @param o
     */

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void reserveForUnpaidOrder(BizOrder o) {
        if (o == null || o.getUserCouponId() == null) {
            return;
        }
        //未被占用、状态正常的优惠券(乐观锁)
        int n = userCouponMapper.update(null, new LambdaUpdateWrapper<UserCoupon>()
                .set(UserCoupon::getOrderId, o.getId())
                .eq(UserCoupon::getId, o.getUserCouponId())
                .eq(UserCoupon::getUserId, o.getUserId())
                .eq(UserCoupon::getStatus, 0)
                .isNull(UserCoupon::getOrderId));//update数据库行锁保证同一时间只有一个线程更新成功
        if (n != 1) {
            throw new BusinessException("优惠券不可用或已被其他订单占用");
        }
    }

    /**
     * 未支付订单释放优惠卷
     *
     * @param o
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void releaseReservationForUnpaidOrder(BizOrder o) {
        if (o == null || o.getUserCouponId() == null) {
            return;
        }
        userCouponMapper.update(null, new LambdaUpdateWrapper<UserCoupon>()
                // 1. 清空绑定的订单ID → 解锁优惠券
                .set(UserCoupon::getOrderId, null)
                // 2. 条件：只能更新“当前这张券”
                .eq(UserCoupon::getId, o.getUserCouponId())
                // 3. 条件：只能释放“绑定当前订单”的券
                .eq(UserCoupon::getOrderId, o.getId())
                // 4. 条件：券必须是“未使用（0）”状态
                .eq(UserCoupon::getStatus, 0));
    }

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void markUsedAfterPayment(BizOrder o) {
        if (o == null || o.getUserCouponId() == null) {
            return;
        }
        UserCoupon uc = userCouponMapper.selectById(o.getUserCouponId());
        if (uc == null || !o.getUserId().equals(uc.getUserId())) {
            log.warn("markUsedAfterPayment skip: missing userCoupon or user mismatch orderId={}", o.getId());
            return;
        }
        if (uc.getStatus() != 0) {
            return;
        }
        if (uc.getOrderId() != null && !uc.getOrderId().equals(o.getId())) {
            throw new BusinessException("优惠券已绑定其他订单，无法核销");
        }
        uc.setStatus(1);
        uc.setOrderId(o.getId());
        uc.setUsedTime(LocalDateTime.now());
        userCouponMapper.updateById(uc);
    }

    /**
     * 优惠券退回用户账户
     *
     * @param o 订单实体
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void returnToWalletIfRedeemable(BizOrder o) {
        returnToWalletIfRedeemable(o, o == null ? null : o.getUserCouponId());
    }

    /**
     * 优惠券退回用户账户
     *
     * @param o            订单实体
     * @param userCouponId 优惠券ID
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void returnToWalletIfRedeemable(BizOrder o, Long userCouponId) {
        if (o == null || userCouponId == null) {
            return;
        }
        UserCoupon uc = userCouponMapper.selectById(userCouponId);
        if (uc == null || !o.getUserId().equals(uc.getUserId())) {
            return;
        }
        //1、已核销优惠卷
        if (Integer.valueOf(1).equals(uc.getStatus())) {

            if (uc.getOrderId() != null && !uc.getOrderId().equals(o.getId())) {
                log.warn("returnToWallet skip: coupon bound to other order userCoupon={} expectOrder={}", uc.getId(), o.getId());
                return;
            }
//            2、查看当前优惠卷是否过期 （0没使用1已使用2已过期）
            Coupon c = couponMapper.selectById(uc.getCouponId());
            LocalDateTime now = LocalDateTime.now();
            int nextStatus = (c != null && c.getEndTime().isAfter(now)) ? 0 : 2;
//           3、优惠券退回用户账户
            userCouponMapper.update(null, new LambdaUpdateWrapper<UserCoupon>()
                    .set(UserCoupon::getOrderId, null)// 清空订单ID
                    .set(UserCoupon::getUsedTime, null)//清空使用时间
                    .set(UserCoupon::getStatus, nextStatus)//恢复优惠卷状态
                    .eq(UserCoupon::getId, uc.getId()));
            return;
        }
        //券状态 = 0未使用，但仍绑定订单 兜底保证解绑
        if (Integer.valueOf(0).equals(uc.getStatus()) && uc.getOrderId() != null && o.getId().equals(uc.getOrderId())) {
            userCouponMapper.update(null, new LambdaUpdateWrapper<UserCoupon>()
                    .set(UserCoupon::getOrderId, null)
                    .set(UserCoupon::getUsedTime, null)
                    .eq(UserCoupon::getId, uc.getId())
                    .eq(UserCoupon::getUserId, o.getUserId()));
        }
    }

    /**
     * 用户提交退款申请：将本单已核销券退回「未使用」，并依赖调用方清空 {@code biz_order.user_coupon_id}。
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void releaseCouponAfterRefundApply(BizOrder o) {
        if (o == null || o.getUserCouponId() == null) {
            return;
        }
        UserCoupon uc = userCouponMapper.selectById(o.getUserCouponId());
        if (uc == null || !o.getUserId().equals(uc.getUserId())) {
            return;
        }
        if (uc.getStatus() != 1) {
            return;
        }
        if (uc.getOrderId() != null && !uc.getOrderId().equals(o.getId())) {
            log.warn("releaseCouponAfterRefundApply skip: coupon bound to other order uc={} order={}", uc.getId(), o.getId());
            return;
        }
        userCouponMapper.update(null, new LambdaUpdateWrapper<UserCoupon>()
                .set(UserCoupon::getStatus, 0)
                .set(UserCoupon::getOrderId, null)
                .set(UserCoupon::getUsedTime, null)
                .eq(UserCoupon::getId, uc.getId())
                .eq(UserCoupon::getUserId, o.getUserId())
                .eq(UserCoupon::getStatus, 1)
                .and(w -> w.isNull(UserCoupon::getOrderId).or().eq(UserCoupon::getOrderId, o.getId())));
    }

    /**
     * 管理员拒绝退款：按申请时快照恢复券为已使用并重新关联本单（调用方需回写 order.user_coupon_id）。
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void restoreCouponAfterRefundRejected(BizOrder o, Long snapshotUserCouponId) {
        if (o == null || snapshotUserCouponId == null) {
            return;
        }
        UserCoupon uc = userCouponMapper.selectById(snapshotUserCouponId);
        if (uc == null || !o.getUserId().equals(uc.getUserId())) {
            return;
        }
        uc.setStatus(1);
        uc.setOrderId(o.getId());
        LocalDateTime used = o.getPayTime() != null ? o.getPayTime() : LocalDateTime.now();
        uc.setUsedTime(used);
        userCouponMapper.updateById(uc);
    }
}
