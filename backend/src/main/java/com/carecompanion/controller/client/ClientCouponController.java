package com.carecompanion.controller.client;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.common.constants.OrderStatus;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.Coupon;
import com.carecompanion.entity.UserCoupon;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.CouponMapper;
import com.carecompanion.mapper.UserCouponMapper;
import com.carecompanion.service.CouponGrabService;
import com.carecompanion.service.CouponStockRedisService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/client/coupon")
@RequiredArgsConstructor
public class ClientCouponController {

    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;
    private final BizOrderMapper orderMapper;
    private final CouponGrabService grabService;
    private final CouponStockRedisService stockRedis;

    private Long uid(Authentication a) {
        return (Long) a.getPrincipal();
    }

    /**
     * 缓存查询抢单大厅
     *
     * @param auth
     * @param page
     * @param size
     * @return
     */
    @GetMapping("/grab/list")
    public R<IPage<Coupon>> grabList(Authentication auth,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        // 1、从缓存查询抢单大厅
        List<Coupon> list = stockRedis.getActiveCoupons(page, size);
        // 2、查询总数量
        long total = stockRedis.getActiveCouponCount();
        Page<Coupon> result = new Page<>(page, size, total);
        // 3、设置优惠卷列表
        result.setRecords(list);
        return R.ok(result);
    }

    /**
     * 抢卷
     * @param auth
     * @param couponId
     * @return
     */
    @PostMapping("/grab/{couponId}")
    public R<?> grab(Authentication auth, @PathVariable Long couponId) {
        grabService.grab(uid(auth), couponId);
        return R.ok();
    }

    /**
     * 获取用户优惠券列表
     *
     * @return
     */
    @GetMapping("/mine")
    public R<IPage<Map<String, Object>>> mine(Authentication auth,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return R.ok(buildMinePage(uid(auth), false, page, size));
    }

    /**
     * 获取用户可用优惠券
     *
     * @return
     */
    @GetMapping("/mine/usable")
    public R<IPage<Map<String, Object>>> mineUsable(Authentication auth,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return R.ok(buildMinePage(uid(auth), true, page, size));
    }

    /**
     * 获取用户优惠券统计信息
     *
     * @return
     */
    @GetMapping("/stats")
    public R<Map<String, Object>> stats(Authentication auth) {
        long uid = uid(auth);
        IPage<Map<String, Object>> pg = buildMinePage(uid, false, 1, Integer.MAX_VALUE);
        List<Map<String, Object>> list = pg.getRecords();
        int unused = 0;
        int used = 0;
        int expired = 0;
        for (Map<String, Object> row : list) {
            Object dso = row.get("displayStatus");
            int ds = dso instanceof Number ? ((Number) dso).intValue() : 0;
            if (ds == 0) {
                unused++;
            } else if (ds == 1) {
                used++;
            } else if (ds == 2) {
                expired++;
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", list.size());
        m.put("unused", unused);
        m.put("used", used);
        m.put("expired", expired);
        return R.ok(m);
    }

    /**
     * 获取用户优惠券使用记录
     *
     * @return
     */
    @GetMapping("/usage/page")
    public R<IPage<Map<String, Object>>> usagePage(Authentication auth,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "15") int size) {
        long userId = uid(auth);
        LambdaQueryWrapper<UserCoupon> q = new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getStatus, 1)
                .orderByDesc(UserCoupon::getUsedTime)
                .orderByDesc(UserCoupon::getId);
        IPage<UserCoupon> pg = userCouponMapper.selectPage(new Page<>(page, size), q);
        List<Map<String, Object>> rows = new ArrayList<>();
        List<Long> orderIds = pg.getRecords().stream()
                .map(UserCoupon::getOrderId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, BizOrder> orderMap = new HashMap<>();
        for (Long oid : orderIds) {
            BizOrder o = orderMapper.selectById(oid);
            if (o != null) {
                orderMap.put(oid, o);
            }
        }
        for (UserCoupon uc : pg.getRecords()) {
            Coupon c = couponMapper.selectById(uc.getCouponId());
            BizOrder o = uc.getOrderId() != null ? orderMap.get(uc.getOrderId()) : null;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("userCoupon", uc);
            row.put("coupon", c);
            row.put("orderSummary", toOrderSummary(o));
            row.put("verifyType", "ORDER_PAY");
            row.put("verifyTypeLabel", "订单支付核销");
            rows.add(row);
        }
        Page<Map<String, Object>> out = new Page<>(pg.getCurrent(), pg.getSize(), pg.getTotal());
        out.setRecords(rows);
        return R.ok(out);
    }

    /**
     * 获取用户优惠券使用详情
     * @param auth
     * @param userCouponId
     * @return
     */
    @GetMapping("/usage/detail/{userCouponId}")
    public R<Map<String, Object>> usageDetail(Authentication auth, @PathVariable Long userCouponId) {
        UserCoupon uc = userCouponMapper.selectById(userCouponId);
        if (uc == null || !uc.getUserId().equals(uid(auth))) {
            return R.fail("记录不存在");
        }
        if (uc.getStatus() != 1) {
            return R.fail("该券尚未核销或已失效");
        }
        Coupon c = couponMapper.selectById(uc.getCouponId());
        BizOrder o = uc.getOrderId() != null ? orderMapper.selectById(uc.getOrderId()) : null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userCoupon", uc);
        m.put("coupon", c);
        m.put("order", o);
        m.put("orderSummary", toOrderSummary(o));
        m.put("orderStatusLabel", o == null ? "" : OrderStatus.labelOf(o.getStatus()));
        m.put("verifyType", "ORDER_PAY");
        m.put("verifyTypeLabel", "订单支付核销");
        m.put("verifyRemark", "用户下单并使用本券支付成功后，系统自动核销并绑定订单。");
        return R.ok(m);
    }

    private static Map<String, Object> toOrderSummary(BizOrder o) {
        Map<String, Object> s = new LinkedHashMap<>();
        if (o == null) {
            s.put("orderId", null);
            s.put("orderNo", null);
            s.put("payAmount", null);
            s.put("hospitalName", null);
            s.put("serviceTime", null);
            s.put("status", null);
            s.put("statusLabel", "");
            return s;
        }
        s.put("orderId", o.getId());
        s.put("orderNo", o.getOrderNo());
        s.put("payAmount", o.getPayAmount());
        s.put("hospitalName", o.getHospitalName());
        s.put("serviceTime", o.getServiceTime());
        s.put("status", o.getStatus());
        s.put("statusLabel", OrderStatus.labelOf(o.getStatus()));
        return s;
    }

    /**
     * 构建用户优惠券列表
     *
     * @param userId
     * @param onlyUsable
     * @param page
     * @param size
     * @return
     */
    private IPage<Map<String, Object>> buildMinePage(long userId, boolean onlyUsable, int page, int size) {
        LambdaQueryWrapper<UserCoupon> q = new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId)
                .orderByDesc(UserCoupon::getGrabTime);// 按领取时间降序排序
        IPage<UserCoupon> pg = userCouponMapper.selectPage(
                new Page<>(onlyUsable ? 1 : page, onlyUsable ? Integer.MAX_VALUE : size), q);
        LocalDateTime now = LocalDateTime.now();
        // 构建优惠券列表
        List<Map<String, Object>> rows = pg.getRecords().stream().map(uc -> {
            Coupon c = couponMapper.selectById(uc.getCouponId());// 查询优惠券详情
            Map<String, Object> m = new HashMap<>();
            m.put("userCoupon", uc);//1、用户优惠券记录
            m.put("coupon", c); //2、优惠券详情

            int st = uc.getStatus();
            /** 优惠券状态：0-待核销，1-已核销，2-已过期，3-已使用，4-绑定订单 */
            if (st == 0 && uc.getOrderId() != null) {
                st = 4;
            }
            /** 判断优惠券是否已过期 */
            if (st == 0 && (c == null || c.getStatus() == null || c.getStatus() != 1 || c.getEndTime().isBefore(now))) {
                st = 2;
            }
            m.put("displayStatus", st);//3、优惠券状态
            return m;
        }).filter(m -> {
            if (!onlyUsable)
                return true;
            // 过滤出待核销优惠券
            int ds = m.get("displayStatus") instanceof Number ? ((Number) m.get("displayStatus")).intValue() : 0;
            return ds == 0;
        }).collect(Collectors.toList());

        if (onlyUsable) {
            int total = rows.size();
            int fromIndex = Math.min((page - 1) * size, total);
            int toIndex = Math.min(page * size, total);
            List<Map<String, Object>> sliced = rows.subList(fromIndex, toIndex);
            Page<Map<String, Object>> out = new Page<>(page, size, total);
            out.setRecords(sliced);
            return out;
        }

        Page<Map<String, Object>> out = new Page<>(pg.getCurrent(), pg.getSize(), pg.getTotal());
        out.setRecords(rows);
        return out;

        // "userCoupon" -> "UserCoupon(id=86022, userld=2, couponld=37, status=0,
        // orderld=null, grabTime=2026-05-18T14:16:58, usedTime=null)"
        // "coupon" -> "Coupon(id=37, name=测试, discountType=1, discountValue=10.00,
        // minAmount=100.00, totalCount=100, remainCount=98, perUserLimit=1, grabMode=1,
        // newUserOnly=0, startTime=2026-05-18T1..显示吕" +
        // "displayStatus" -> 0
    }
}
