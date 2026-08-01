package com.carecompanion.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.constants.OrderStatus;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.entity.*;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.mapper.BizReviewMapper;
import com.carecompanion.mapper.CouponMapper;
import com.carecompanion.mapper.PaymentRecordMapper;
import com.carecompanion.mapper.ProviderEarningMapper;
import com.carecompanion.mapper.ServiceTypeItemMapper;
import com.carecompanion.mapper.ServiceTypeMapper;
import com.carecompanion.mapper.UserCouponMapper;
import com.carecompanion.service.ClientRefundApplicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {
    // 自动指派超时时间，默认 2 小时（7200 秒）
//    private static final int GRAB_TIMEOUT_SECONDS = 7200;
    private static final int GRAB_TIMEOUT_SECONDS = 5;

    private final BizOrderMapper orderMapper;
    private final ServiceTypeMapper serviceTypeMapper;
    private final ServiceTypeItemMapper serviceTypeItemMapper;
    private final UserCouponMapper userCouponMapper;
    private final CouponMapper couponMapper;
    private final PaymentRecordMapper paymentMapper;
    private final ProviderEarningMapper earningMapper;
    private final BizProviderMapper providerMapper;
    private final RedissonClient redisson;
    private final SystemConfigService configService;
    private final OrderGrabRedisService grabRedis;
    private final CouponStockRedisService couponStockRedis;
    private final RabbitTemplate rabbitTemplate;
    private final BizReviewMapper reviewMapper;
    private final ProviderLevelService providerLevelService;
    private final UserCouponRedeemService userCouponRedeemService;
    private final ProviderAutoGrabRedisService autoGrabService;
    private final OrderMessageService orderMessageService;
    private final ClientRefundApplicationService refundApplicationService;

    @Value("${carecompanion.rabbitmq-enabled:false}")
    private boolean rabbitEnabled;

    /**
     * 创建订单
     */
    @Transactional(rollbackFor = Exception.class)
    public BizOrder createOrder(Long userId, Long serviceTypeId, LocalDateTime serviceTime,
                                int durationMinutes, String hospitalName, String serviceCity, String serviceAddressDetail,
                                String contactPhone, String remark, Long userCouponId, List<Long> addonItemIds) {
        // 1. 加分布式锁 防止统一用户重复下单
        String lockKey = "order:submit:" + userId;
        RLock lock = redisson.getLock(lockKey);
        try {
            // 锁等待与过期设置：设置8秒枪锁等待期，锁有效期25秒防止死锁
            if (!lock.tryLock(8, 25, TimeUnit.SECONDS)) {
                throw new BusinessException("系统繁忙，请稍后重试");
            }
            // 2、 校验服务是否可用
            ServiceType st = serviceTypeMapper.selectById(serviceTypeId);
            if (st == null || st.getStatus() != 1) {
                throw new BusinessException("服务类型不可用");
            }

            BigDecimal base = st.getPrice() == null ? BigDecimal.ZERO : st.getPrice();// 服务价格
            BigDecimal addonAmount = BigDecimal.ZERO;// 子项价格
            List<Map<String, Object>> snapItems = new ArrayList<>();

            // 3、附加服务遍历校验与价格统计
            if (addonItemIds != null && !addonItemIds.isEmpty()) {
                // 子项list
                List<Long> ids = addonItemIds.stream().filter(id -> id != null && id > 0).distinct().limit(20)
                        .collect(Collectors.toList());

                for (Long aid : ids) {
                    // 校验
                    ServiceTypeItem it = serviceTypeItemMapper.selectById(aid);
                    if (it == null || it.getStatus() == null || it.getStatus() != 1) {
                        throw new BusinessException("加购项不可用");
                    }
                    // 附加服务是否属于当前选择的主服务
                    if (!it.getServiceTypeId().equals(serviceTypeId)) {
                        throw new BusinessException("加购项与服务类型不匹配");
                    }
                    // 获取附加服务的价格，累加到 addonAmount 中
                    BigDecimal ep = it.getExtraPrice() == null ? BigDecimal.ZERO : it.getExtraPrice();
                    addonAmount = addonAmount.add(ep);
                    // 保存附加服务快照
                    Map<String, Object> one = new HashMap<>();
                    one.put("id", it.getId());
                    one.put("name", it.getName());
                    one.put("extraPrice", ep);
                    snapItems.add(one);
                }
            }

            // 4、计算原价
            BigDecimal total = base.add(addonAmount);
            BigDecimal discount = BigDecimal.ZERO;
            Long ucId = null;
            // 5、优惠卷校验
            if (userCouponId != null) {
                UserCoupon uc = userCouponMapper.selectById(userCouponId);
                if (uc == null || !uc.getUserId().equals(userId) || uc.getStatus() != 0) {
                    throw new BusinessException("优惠券不可用");
                }
                if (uc.getOrderId() != null) {
                    throw new BusinessException("优惠券已关联其他订单，请先完成或取消该订单");
                }
                Coupon cp = couponMapper.selectById(uc.getCouponId());
                if (cp == null || cp.getStatus() != 1) {
                    throw new BusinessException("优惠券已失效");
                }
                if (cp.getNewUserOnly() != null && cp.getNewUserOnly() == 1) {
                    boolean newUser = orderMapper.selectCount(new LambdaQueryWrapper<BizOrder>()
                            .eq(BizOrder::getUserId, userId)
                            .eq(BizOrder::getPayStatus, 1)) == 0;
                    if (!newUser) {
                        throw new BusinessException("该优惠券仅限新用户使用");
                    }
                }
                LocalDateTime now = LocalDateTime.now();
                if (now.isBefore(cp.getStartTime()) || now.isAfter(cp.getEndTime())) {
                    throw new BusinessException("优惠券不在有效期内");
                }
                if (base.compareTo(cp.getMinAmount()) < 0) {
                    throw new BusinessException("陪诊服务金额未达到优惠券使用门槛");
                }
                discount = calcDiscount(base, cp);
                ucId = uc.getId();
            }
            // 6、计算最终支付金额 基础价 - 优惠 + 附加费
            BigDecimal pay = base.subtract(discount).add(addonAmount).max(new BigDecimal("0.01"));
            // 7、构建订单数据
            BizOrder o = new BizOrder();
            o.setOrderNo("PZ" + IdUtil.getSnowflakeNextIdStr());
            o.setUserId(userId);
            o.setServiceTypeId(serviceTypeId);
            o.setServiceTime(serviceTime);
            o.setServiceDuration(durationMinutes);// 服务时长
            o.setHospitalName(hospitalName == null ? "" : hospitalName);
            o.setServiceCity(serviceCity == null ? "" : serviceCity.trim());
            o.setServiceAddressDetail(serviceAddressDetail == null ? "" : serviceAddressDetail.trim());
            o.setContactPhone(contactPhone);
            o.setRemark(remark == null ? "" : remark);
            o.setTotalAmount(total);// 原价
            o.setDiscountAmount(discount);// 优惠金额
            o.setServiceAddonAmount(addonAmount);// 附加费
            Map<String, Object> snap = new HashMap<>();
            snap.put("items", snapItems);
            o.setServiceAddonSnapshot(JSONUtil.toJsonStr(snap));// 附加服务快照
            o.setPayAmount(pay);// 最终支付金额
            o.setUserCouponId(ucId);
            o.setStatus(OrderStatus.WAIT_PAY.getCode());// 待支付
            o.setPayStatus(0);// 未支付
            orderMapper.insert(o);
            // 8、锁定优惠券1单1用
            userCouponRedeemService.reserveForUnpaidOrder(o);

            // publishOrder("order.create", o.getId());
            return o;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("操作中断");
        } finally {
            // 释放锁
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private BigDecimal calcDiscount(BigDecimal total, Coupon cp) {
        if (cp.getDiscountType() == 1) {
            return cp.getDiscountValue().min(total.subtract(new BigDecimal("0.01")));
        }
        BigDecimal ratio = cp.getDiscountValue();
        BigDecimal pay = total.multiply(ratio).setScale(2, RoundingMode.HALF_UP);
        return total.subtract(pay).max(BigDecimal.ZERO);
    }

    /**
     * 发送消息通知
     *
     * @param routing
     * @param orderId
     */
    private void publishOrder(String routing, Long orderId) {
        if (rabbitEnabled && rabbitTemplate != null) {
            try {

                rabbitTemplate.convertAndSend("order.exchange", routing, orderId.toString());
            } catch (Exception e) {
                log.warn("mq publish skip: {}", e.getMessage());
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void paySuccess(Long orderId, Long userId, boolean mock) {
        BizOrder o = orderMapper.selectById(orderId);
        if (o == null || !o.getUserId().equals(userId)) {
            throw new BusinessException("订单不存在");
        }
        if (Integer.valueOf(1).equals(o.getPayStatus())) {
            log.warn("paySuccess: order {} already paid, skip", orderId);
            return;
        }
        if (o.getStatus() != OrderStatus.WAIT_PAY.getCode()) {
            throw new BusinessException("订单状态不可支付");
        }
        o.setPayStatus(1);
        o.setPayTime(LocalDateTime.now());
        o.setStatus(OrderStatus.WAIT_GRAB.getCode());
        o.setGrabPoolAt(LocalDateTime.now());
        int updated = orderMapper.updateById(o);
        log.info("paySuccess: order {} updated, rows={}, grabPoolAt={}", orderId, updated, o.getGrabPoolAt());

        userCouponRedeemService.markUsedAfterPayment(o);
        PaymentRecord p = new PaymentRecord();
        p.setOrderId(o.getId());
        p.setOrderNo(o.getOrderNo());
        p.setAmount(o.getPayAmount());
        p.setChannel(mock ? "mock" : "alipay");
        p.setTradeNo(mock ? "MOCK" + System.currentTimeMillis() : "");
        p.setStatus(1);
        paymentMapper.insert(p);
        publishOrder("order.pay", o.getId());
        orderMessageService.sendOrderPayNotification(o.getId());
        grabRedis.addToPool(o.getId(), buildPoolOrderJson(o));
        publishOrder("order.new", o.getId());
    }

    /**
     * 更新订单为已支付，进入抢单池 订单号 交易单号
     *
     * @param orderNo
     * @param tradeNo
     */
    @Transactional(rollbackFor = Exception.class)
    public void confirmPayFromAlipay(String orderNo, String tradeNo) {
        if (orderNo == null)
            return;
        // 1、获取订单锁
        RLock lock = redisson.getLock("pay:notify:" + orderNo);// 支付宝重复回调，导致订单被多次标记为已支付
        try {
            // 枪锁：3 秒等待，15 秒自动释放
            if (!lock.tryLock(3, 15, TimeUnit.SECONDS)) {
                return;
            }
            // 2、查询订单状态，是否已支付 待支付订单修改
            BizOrder o = orderMapper.selectOne(new LambdaQueryWrapper<BizOrder>().eq(BizOrder::getOrderNo, orderNo));
            if (o == null)
                return;
            if (Integer.valueOf(1).equals(o.getPayStatus())) {
                return;
            }
            if (o.getStatus() != OrderStatus.WAIT_PAY.getCode()) {
                return;
            }
            // 3、更新订单状态为已支付进入抢单池
            doMarkPaidAlipay(o, tradeNo);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    // 更新订单状态为已支付进入抢单池
    private void doMarkPaidAlipay(BizOrder o, String tradeNo) {
        // 1、更新订单状态为已支付
        o.setPayStatus(1);
        o.setPayTime(LocalDateTime.now());
        o.setStatus(OrderStatus.WAIT_GRAB.getCode());
        o.setGrabPoolAt(LocalDateTime.now());
        int updated = orderMapper.updateById(o);
        log.info("doMarkPaidAlipay: order {} updated, rows={}, grabPoolAt={}", o.getId(), updated, o.getGrabPoolAt());
        // 2、更新优惠券状态为已使用，插入优惠卷使用记录
        userCouponRedeemService.markUsedAfterPayment(o);
        PaymentRecord p = new PaymentRecord();
        p.setOrderId(o.getId());
        p.setOrderNo(o.getOrderNo());
        p.setAmount(o.getPayAmount());
        p.setChannel("alipay");
        p.setTradeNo(tradeNo == null ? "" : tradeNo);
        p.setStatus(1);
        paymentMapper.insert(p);
        publishOrder("order.pay", o.getId());
        // 3、发送订单支付通知
        orderMessageService.sendOrderPayNotification(o.getId());
        // 4、将订单添加到抢单池
        grabRedis.addToPool(o.getId(), buildPoolOrderJson(o));
        publishOrder("order.new", o.getId());
    }

    /**
     * 取消订单
     *
     * @param orderId
     * @param userId
     * @param reason
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancelOrderUser(Long orderId, Long userId, String reason) {
        // 1、 查询订单校验是不是当前用户的订单
        BizOrder o = orderMapper.selectById(orderId);
        if (o == null || !o.getUserId().equals(userId)) {
            throw new BusinessException("订单不存在");
        }
        // 2、判断订单状态
        // a 待支付状态（WAIT_PAY）
        if (o.getStatus() == OrderStatus.WAIT_PAY.getCode()) {
            // 释放优惠券
            userCouponRedeemService.releaseReservationForUnpaidOrder(o);
            // 设置订单状态为 已取消
            o.setStatus(OrderStatus.CANCELLED.getCode());
            o.setCancelReason(reason);
            // 更新数据库
            orderMapper.updateById(o);
            return;
        }
        // b 待抢单 / 派单中
        if (o.getStatus() == OrderStatus.WAIT_GRAB.getCode()
                || o.getStatus() == OrderStatus.DISPATCHING.getCode()) {
            // 已支付的订单走退款流程
            if (o.getPayStatus() == 1) {
                refundApplicationService.apply(userId, orderId, reason);
            } else {
                // 未支付
                // 退还优惠券
                userCouponRedeemService.returnToWalletIfRedeemable(o);
                o.setGrabPoolAt(null);
                // 设置取消状态
                o.setStatus(OrderStatus.CANCELLED.getCode());
                o.setCancelReason(reason);
                orderMapper.updateById(o);
                // TODO从抢单池移除
                grabRedis.removeFromPool(orderId);
            }
            return;
        }
        throw new BusinessException("当前状态不可取消");
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancelOrderAdmin(Long orderId, String reason) {
        BizOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BusinessException("订单不存在");
        }
        int st = o.getStatus();
        if (st == OrderStatus.CANCELLED.getCode() || st == OrderStatus.COMPLETED.getCode()) {
            throw new BusinessException("订单已结束");
        }
        String r = reason == null || reason.isBlank() ? "平台取消" : reason.trim();
        if (st == OrderStatus.WAIT_PAY.getCode()) {
            userCouponRedeemService.releaseReservationForUnpaidOrder(o);
            o.setStatus(OrderStatus.CANCELLED.getCode());
            o.setCancelReason(r);
            orderMapper.updateById(o);
            return;
        }
        if (st == OrderStatus.WAIT_GRAB.getCode() || st == OrderStatus.DISPATCHING.getCode()) {
            // 已支付的订单取消时进入退款中
            if (o.getPayStatus() == 1) {
                // 调用退款申请服务
                refundApplicationService.apply(o.getUserId(), orderId, r);
            } else {
                userCouponRedeemService.returnToWalletIfRedeemable(o);
                o.setGrabPoolAt(null);
                o.setStatus(OrderStatus.CANCELLED.getCode());
                o.setCancelReason(r);
                orderMapper.updateById(o);
                grabRedis.removeFromPool(orderId);
            }
            return;
        }
        if (st == OrderStatus.WAIT_SERVICE.getCode() || st == OrderStatus.IN_SERVICE.getCode()) {
            if (st == OrderStatus.WAIT_SERVICE.getCode()) {
                // 已支付的订单取消时进入退款中
                if (o.getPayStatus() == 1) {
                    // 调用退款申请服务
                    refundApplicationService.apply(o.getUserId(), orderId, r);
                } else {
                    userCouponRedeemService.returnToWalletIfRedeemable(o);
                    o.setStatus(OrderStatus.CANCELLED.getCode());
                    o.setCancelReason(r);
                    orderMapper.updateById(o);
                    grabRedis.removeFromPool(orderId);
                }
            } else {
                o.setStatus(OrderStatus.CANCELLED.getCode());
                o.setCancelReason(r);
                orderMapper.updateById(o);
                grabRedis.removeFromPool(orderId);
            }
            return;
        }
        throw new BusinessException("当前状态不可平台取消");
    }

    @Transactional(rollbackFor = Exception.class)
    public int dispatchToGrabPool() {
        int delayMin = configService.getInt("grab_dispatch_delay_minutes", 1);
        LocalDateTime before = LocalDateTime.now().minusMinutes(delayMin);
        List<BizOrder> list = orderMapper.selectList(new LambdaQueryWrapper<BizOrder>()
                .eq(BizOrder::getStatus, OrderStatus.WAIT_GRAB.getCode())
                .eq(BizOrder::getPayStatus, 1)
                .le(BizOrder::getPayTime, before)
                .last("LIMIT 50"));
        int n = 0;
        LocalDateTime poolAt = LocalDateTime.now();
        for (BizOrder o : list) {
            o.setGrabPoolAt(poolAt);
            orderMapper.updateById(o);
            grabRedis.addToPool(o.getId(), buildPoolOrderJson(o));
            n++;
            publishOrder("order.new", o.getId());
        }
        return n;
    }

    public List<Long> listStaleGrabOrderIds() {
        // 现在时间 - 超时时间 = 最后期限
        LocalDateTime deadline = LocalDateTime.now().minusSeconds(GRAB_TIMEOUT_SECONDS);

        List<BizOrder> list = orderMapper.selectList(new LambdaQueryWrapper<BizOrder>()
                .eq(BizOrder::getStatus, OrderStatus.WAIT_GRAB.getCode())
                .isNotNull(BizOrder::getGrabPoolAt)
                .le(BizOrder::getGrabPoolAt, deadline)
                .last("LIMIT 50"));

        log.info("auto-assign query: deadline={}, found {} stale orders", deadline, list.size());
        if (!list.isEmpty()) {
            log.info("stale order ids: {}", list.stream().map(BizOrder::getId).collect(Collectors.toList()));
        }

        return list.stream().map(BizOrder::getId).collect(Collectors.toList());
    }

    /**
     * 自动分配抢单
     *
     * @param orderId
     * @return
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean autoAssignGrabOrderIfStale(Long orderId) {
//        1、加分布式锁
        RLock lock = redisson.getLock("order:auto-assign:" + orderId);
        try {
            if (!lock.tryLock(5, 25, TimeUnit.SECONDS)) {
                return false;
            }
            LocalDateTime deadline = LocalDateTime.now().minusSeconds(GRAB_TIMEOUT_SECONDS);
            BizOrder o = orderMapper.selectById(orderId);
//            订单不存在 || 不是抢单中状态 || 已经有师傅了
            if (o == null || o.getStatus() != OrderStatus.WAIT_GRAB.getCode() || o.getProviderId() != null) {
                return false;
            }
//            订单还没超时
            if (o.getGrabPoolAt() == null || o.getGrabPoolAt().isAfter(deadline)) {
                return false;
            }
//           2、 找出所有可以接单的陪诊师
            List<BizProvider> candidates = providerMapper.selectList(new LambdaQueryWrapper<BizProvider>()
                    .eq(BizProvider::getCertStatus, 1)
                    .eq(BizProvider::getStatus, 1));
//            3、开了自动接单按钮的人
            List<BizProvider> eligible = candidates.stream()
                    .filter(p -> autoGrabService.isAutoGrabEnabled(p.getId()))
                    .collect(Collectors.toList());

            log.info("auto-assign order {}: found {} total providers, {} with auto-grab enabled",
                    orderId, candidates.size(), eligible.size());

            if (eligible.isEmpty()) {
                log.warn("auto-assign order {} skipped: no provider with auto_grab enabled", orderId);
                return false;
            }
//         5、 随机打乱陪诊师顺序
            Collections.shuffle(eligible);
            for (BizProvider provider : eligible) {
                try {
//                    6、调用抢单接口
                    grabOrder(provider.getId(), orderId);
                    log.info("auto-assign order {} -> provider {}", orderId, provider.getId());
                    return true;
                } catch (BusinessException e) {
                    log.warn("auto-assign provider {} grab failed: {}", provider.getId(), e.getMessage());
                }
            }
            log.warn("auto-assign order {} failed: all {} eligible providers failed to grab", orderId, eligible.size());
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 抢单
     *
     * @param providerId
     * @param orderId
     */
    public void grabOrder(Long providerId, Long orderId) {
        //1、抢单
        int r = grabRedis.tryGrab(orderId, providerId);
        if (r == -1) {
            throw new BusinessException("您已抢过该订单");
        }
        if (r == -2 || r == -4) {
            throw new BusinessException("订单已被其他陪诊师抢走");
        }
        if (r == -3) {
            throw new BusinessException("抢单失败");
        }
        if (r == -5) {
            throw new BusinessException("抢单失败，请重试");
        }
        if (r <= 0) {
            throw new BusinessException("订单不在抢单池");
        }

        log.info("[抢单] 成功: providerId={}, orderId={}", providerId, orderId);
        try {
            //2、异步落库
            rabbitTemplate.convertAndSend("order.exchange", "order.grab.commit",
                    providerId + "|" + orderId);
        } catch (Exception e) {
            log.error("[抢单] MQ发送失败，回滚Redis: providerId={}, orderId={}", providerId, orderId, e);
            grabRedis.rollbackGrab(providerId, orderId);
            throw new BusinessException("抢单成功，系统繁忙，请刷新后重试");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void startService(Long providerId, Long orderId) {
        BizOrder o = mustProviderOrder(providerId, orderId, OrderStatus.WAIT_SERVICE.getCode());
        o.setStatus(OrderStatus.IN_SERVICE.getCode());
        o.setServiceStartTime(LocalDateTime.now());
        orderMapper.updateById(o);
    }

    @Transactional(rollbackFor = Exception.class)
    public void completeService(Long providerId, Long orderId, List<String> extraProofUrls) {
        BizOrder o = mustProviderOrder(providerId, orderId, OrderStatus.IN_SERVICE.getCode());
        mergeProofUrls(o, extraProofUrls);
        o.setStatus(OrderStatus.COMPLETED.getCode());
        o.setServiceEndTime(LocalDateTime.now());
        BigDecimal rate = configService.getDecimal("provider_commission_rate", new BigDecimal("0.75"));
        BigDecimal income = o.getPayAmount().multiply(rate).setScale(2, RoundingMode.HALF_UP);
        o.setProviderIncome(income);
        orderMapper.updateById(o);
        ProviderEarning e = new ProviderEarning();
        e.setProviderId(providerId);
        e.setOrderId(orderId);
        e.setAmount(income);
        e.setType(1);
        earningMapper.insert(e);
        BizProvider p = providerMapper.selectById(providerId);
        List<BizOrder> completedOrders = orderMapper.selectList(
                new LambdaQueryWrapper<BizOrder>()
                        .eq(BizOrder::getProviderId, providerId)
                        .eq(BizOrder::getStatus, OrderStatus.COMPLETED.getCode()));
        BigDecimal totalEarning = completedOrders.stream()
                .map(o2 -> o2.getProviderIncome() == null ? BigDecimal.ZERO : o2.getProviderIncome())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        p.setTotalEarning(totalEarning);
        providerMapper.updateById(p);
        providerLevelService.recalculateLevel(providerId);
        orderMessageService.sendOrderCompleteNotification(orderId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void appendServiceProofUrl(Long providerId, Long orderId, String url) {
        BizOrder o = mustProviderOrderForActiveService(providerId, orderId);
        mergeProofUrls(o, url == null ? List.of() : List.of(url));
        orderMapper.updateById(o);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateServiceProgressNote(Long providerId, Long orderId, String note) {
        BizOrder o = mustProviderOrderForActiveService(providerId, orderId);
        String n = note == null ? "" : note.trim();
        if (n.length() > 1000) {
            n = n.substring(0, 1000);
        }
        o.setServiceProgressNote(n);
        orderMapper.updateById(o);
    }

    private void mergeProofUrls(BizOrder o, List<String> urls) {
        if (urls == null || urls.isEmpty()) {
            return;
        }
        List<String> list = new ArrayList<>();
        String ex = o.getServiceProofUrls();
        if (ex != null && !ex.isBlank()) {
            try {
                list.addAll(JSONUtil.toList(JSONUtil.parseArray(ex), String.class));
            } catch (Exception ignored) {
            }
        }
        for (String u : urls) {
            if (u == null) {
                continue;
            }
            String t = u.trim();
            if (t.isEmpty() || t.length() > 800) {
                continue;
            }
            if (!list.contains(t)) {
                list.add(t);
            }
            if (list.size() > 12) {
                throw new BusinessException("服务凭证最多12个文件（含图片/视频）");
            }
        }
        o.setServiceProofUrls(JSONUtil.toJsonStr(list));
    }

    private BizOrder mustProviderOrder(Long providerId, Long orderId, int expectStatus) {
        BizOrder o = orderMapper.selectById(orderId);
        if (o == null || !providerId.equals(o.getProviderId())) {
            throw new BusinessException("订单不存在");
        }
        if (o.getStatus() != expectStatus) {
            throw new BusinessException("订单状态不正确");
        }
        return o;
    }

    private BizOrder mustProviderOrderForActiveService(Long providerId, Long orderId) {
        BizOrder o = orderMapper.selectById(orderId);
        if (o == null || !providerId.equals(o.getProviderId())) {
            throw new BusinessException("订单不存在");
        }
        int s = o.getStatus();
        if (s != OrderStatus.WAIT_SERVICE.getCode() && s != OrderStatus.IN_SERVICE.getCode()) {
            throw new BusinessException("当前状态不可上传凭证或备注");
        }
        return o;
    }

    public IPage<BizOrder> pageUser(Long userId, Integer status, int page, int size) {
        LambdaQueryWrapper<BizOrder> q = new LambdaQueryWrapper<BizOrder>()
                .eq(BizOrder::getUserId, userId)
                .orderByDesc(BizOrder::getCreateTime);
        if (status != null) {
            q.eq(BizOrder::getStatus, status);
        }
        IPage<BizOrder> p = orderMapper.selectPage(new Page<>(page, size), q);
        fillReviewedOnOrders(p.getRecords());
        return p;
    }

    private void fillReviewedOnOrders(List<BizOrder> orders) {
        if (orders == null || orders.isEmpty()) {
            return;
        }
        List<Long> ids = orders.stream().map(BizOrder::getId).collect(Collectors.toList());
        List<BizReview> revs = reviewMapper.selectList(
                new LambdaQueryWrapper<BizReview>().in(BizReview::getOrderId, ids));
        Set<Long> reviewedIds = revs.stream().map(BizReview::getOrderId).collect(Collectors.toSet());
        for (BizOrder o : orders) {
            o.setReviewed(reviewedIds.contains(o.getId()));
        }
    }

    /**
     * 抢单池订单
     *
     * @param page
     * @param size
     * @return
     */
    public IPage<BizOrder> pageGrabPool(int page, int size) {
//       1、判断订单数量
        long total = grabRedis.getPoolTotal();
        if (total == 0) {
            return new Page<>(page, size, 0);
        }
//      2、获取抢单池订单信息
        List<String> jsons = grabRedis.getPoolOrderJsons(page, size);

        List<BizOrder> orders = jsons.stream()
                .map(json -> JSONUtil.toBean(json, BizOrder.class))
                .collect(Collectors.toList());
//      3、创建抢单池订单分页数据
        IPage<BizOrder> result = new Page<>(page, size, total);
        result.setRecords(orders);
        return result;
    }

    /**
     * 构建订单 JSON 字符串
     *
     * @param o
     * @return
     */
    private String buildPoolOrderJson(BizOrder o) {
        if (o.getServiceTypeId() != null) {
            ServiceType st = serviceTypeMapper.selectById(o.getServiceTypeId());
            if (st != null) {
                o.setServiceTypeName(st.getName());
            }
        }
        return JSONUtil.toJsonStr(o);
    }

    public IPage<BizOrder> pageProvider(Long providerId, Integer status, int page, int size) {
        LambdaQueryWrapper<BizOrder> q = new LambdaQueryWrapper<BizOrder>()
                .eq(BizOrder::getProviderId, providerId)
                .orderByDesc(BizOrder::getCreateTime);
        if (status != null) {
            q.eq(BizOrder::getStatus, status);
        }
        return orderMapper.selectPage(new Page<>(page, size), q);
    }

    public BizOrder getById(Long id) {
        return orderMapper.selectById(id);
    }

    public void attachProofListView(BizOrder o) {
        if (o == null) {
            return;
        }
        // 把 JSON 字符串 → 转成 List<String>
        o.setServiceProofList(parseStoredProofUrls(o.getServiceProofUrls()));
    }

    public static List<String> parseStoredProofUrls(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return JSONUtil.toList(JSONUtil.parseArray(json), String.class);
        } catch (Exception e) {
            return List.of();
        }
    }

    public BizReview findReviewByOrderId(Long orderId) {
        return reviewMapper.selectOne(new LambdaQueryWrapper<BizReview>().eq(BizReview::getOrderId, orderId));
    }

    @Transactional(rollbackFor = Exception.class)
    public void submitReview(Long userId, Long orderId, int score, String content) {
        BizOrder o = orderMapper.selectById(orderId);
        if (o == null || !o.getUserId().equals(userId) || o.getStatus() != OrderStatus.COMPLETED.getCode()) {
            throw new BusinessException("不可评价");
        }
        if (o.getProviderId() == null)
            throw new BusinessException("订单无服务人员");
        if (score < 1 || score > 5)
            throw new BusinessException("评分1-5");
        Long c = reviewMapper.selectCount(new LambdaQueryWrapper<BizReview>().eq(BizReview::getOrderId, orderId));
        if (c != null && c > 0)
            throw new BusinessException("已评价过");
        BizReview r = new BizReview();
        r.setOrderId(orderId);
        r.setUserId(userId);
        r.setProviderId(o.getProviderId());
        r.setScore(score);
        r.setContent(content == null ? "" : content);
        reviewMapper.insert(r);
    }

    public Map<String, Object> mineOrderStats(Long userId) {
        List<Map<String, Object>> rows = orderMapper.countGroupByStatusForUser(userId);
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (int s = 0; s <= 6; s++) {
            byStatus.put(String.valueOf(s), 0L);
        }
        long total = 0;
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                if (row.get("status") == null || row.get("cnt") == null) {
                    continue;
                }
                int st = ((Number) row.get("status")).intValue();
                long c = ((Number) row.get("cnt")).longValue();
                if (st >= 0 && st <= 6) {
                    byStatus.put(String.valueOf(st), c);
                    total += c;
                }
            }
        }
        Map<String, String> statusLabels = new LinkedHashMap<>();
        for (OrderStatus os : OrderStatus.values()) {
            statusLabels.put(String.valueOf(os.getCode()), os.getLabel());
        }
        Map<String, Object> out = new HashMap<>();
        out.put("total", total);
        out.put("byStatus", byStatus);
        out.put("statusLabels", statusLabels);
        out.put("pendingReviewCount", countPendingReviewForUser(userId));
        return out;
    }

    public IPage<BizOrder> pagePendingReviewForUser(Long userId, int page, int size) {
        return orderMapper.selectPendingReviewPage(new Page<>(page, size), userId);
    }

    public long countPendingReviewForUser(Long userId) {
        return orderMapper.countPendingReviewForUser(userId);
    }
}