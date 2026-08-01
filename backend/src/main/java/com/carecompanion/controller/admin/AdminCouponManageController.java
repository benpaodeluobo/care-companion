package com.carecompanion.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.common.constants.OrderStatus;
import com.carecompanion.dto.UserCouponUsageRow;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.Coupon;
import com.carecompanion.entity.UserCoupon;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.CouponMapper;
import com.carecompanion.mapper.UserCouponMapper;
import com.carecompanion.service.CouponStockRedisService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 优惠券管理
 */
@RestController
@RequestMapping("/admin/coupon")
@RequiredArgsConstructor
public class AdminCouponManageController {
    private final CouponMapper mapper;
    private final UserCouponMapper userCouponMapper;
    private final BizOrderMapper orderMapper;
    private final CouponStockRedisService stockRedisService;


    @GetMapping("/page")
    public R<?> page(@RequestParam(required = false) Integer discountType,
                     @RequestParam(required = false) Integer status,
                     @RequestParam(defaultValue = "1") int page,
                     @RequestParam(defaultValue = "14") int size) {
        LambdaQueryWrapper<Coupon> q = new LambdaQueryWrapper<Coupon>().orderByDesc(Coupon::getCreateTime);
        if (discountType != null) q.eq(Coupon::getDiscountType, discountType);
        if (status != null) q.eq(Coupon::getStatus, status);
        return R.ok(mapper.selectPage(new Page<>(page, size), q));
    }

    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public void exportCsv(@RequestParam(required = false) Integer discountType,
                          @RequestParam(required = false) Integer status,
                          @RequestParam(defaultValue = "8000") int limit,
                          HttpServletResponse response) throws IOException {
        int lim = Math.min(Math.max(limit, 1), 20000);
        LambdaQueryWrapper<Coupon> q = new LambdaQueryWrapper<Coupon>().orderByDesc(Coupon::getCreateTime);
        if (discountType != null) {
            q.eq(Coupon::getDiscountType, discountType);
        }
        if (status != null) {
            q.eq(Coupon::getStatus, status);
        }
        q.last("LIMIT " + lim);
        List<Coupon> list = mapper.selectList(q);

        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"coupons-export.csv\"");

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        PrintWriter w = response.getWriter();
        w.write('\uFEFF');
        w.println("ID,名称,类型,面值/折扣,门槛,总库存,剩余,每人限领,抢券模式,开始,结束,状态,创建时间");
        for (Coupon c : list) {
            w.print(c.getId());
            w.print(',');
            w.print(csv(c.getName()));
            w.print(',');
            w.print(c.getDiscountType() != null && c.getDiscountType() == 1 ? "满减" : "折扣");
            w.print(',');
            w.print(c.getDiscountValue() == null ? "" : c.getDiscountValue().toPlainString());
            w.print(',');
            w.print(c.getMinAmount() == null ? "" : c.getMinAmount().toPlainString());
            w.print(',');
            w.print(c.getTotalCount() == null ? "" : c.getTotalCount());
            w.print(',');
            w.print(c.getRemainCount() == null ? "" : c.getRemainCount());
            w.print(',');
            w.print(c.getPerUserLimit() == null ? "" : c.getPerUserLimit());
            w.print(',');
            w.print(c.getGrabMode() != null && c.getGrabMode() == 1 ? "可抢" : "仅发放");
            w.print(',');
            w.print(c.getStartTime() == null ? "" : csv(c.getStartTime().format(fmt)));
            w.print(',');
            w.print(c.getEndTime() == null ? "" : csv(c.getEndTime().format(fmt)));
            w.print(',');
            w.print(c.getStatus() != null && c.getStatus() == 1 ? "启用" : "停用");
            w.print(',');
            w.println(c.getCreateTime() == null ? "" : csv(c.getCreateTime().format(fmt)));
        }
        w.flush();
    }

    private static String csv(String s) {
        if (s == null || s.isEmpty()) {
            return s == null ? "" : s;
        }
        boolean need = s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0;
        String t = s.replace("\"", "\"\"");
        return need ? "\"" + t + "\"" : t;
    }

    /**
     * 优惠卷统计列表
     *
     * @return
     */
    @GetMapping("/stats")
    public R<Map<String, Object>> stats() {
        Map<String, Object> m = new HashMap<>();
//券模板总数
        m.put("templateCount", mapper.selectCount(new LambdaQueryWrapper<>()));
//用户持有记录总数
        m.put("userCouponTotal", userCouponMapper.selectCount(new LambdaQueryWrapper<>()));
//未使用数量
        m.put("grabbedUnused", userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>().eq(UserCoupon::getStatus, 0)));
//已使用数量
        m.put("used", userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>().eq(UserCoupon::getStatus, 1)));
//已过期
        m.put("expired", userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>().eq(UserCoupon::getStatus, 2)));

        return R.ok(m);
    }

    @GetMapping("/usage/page")
    public R<?> usagePage(@RequestParam(required = false) String phone,
                          @RequestParam(required = false) Integer status,
                          @RequestParam(defaultValue = "1") int page,
                          @RequestParam(defaultValue = "10") int size) {
        Page<UserCouponUsageRow> p = new Page<>(page, size);
        return R.ok(userCouponMapper.selectUsagePage(p, status, phone));
    }

    /**
     * 核销记录分页（仅已使用/已核销）
     */
    @GetMapping("/verify/page")
    public R<?> verifyPage(@RequestParam(required = false) String phone,
                           @RequestParam(required = false) String orderNo,
                           @RequestParam(required = false) String couponName,
                           @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime usedBegin,
                           @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime usedEnd,
                           @RequestParam(defaultValue = "1") int page,
                           @RequestParam(defaultValue = "10") int size) {
        Page<UserCouponUsageRow> p = new Page<>(page, size);
        return R.ok(userCouponMapper.selectVerifyPage(p, phone, orderNo, couponName, usedBegin, usedEnd));
    }

    /**
     * 单条核销详情（user_coupon.id，须为已核销）
     */
    @GetMapping("/verify/{id}")
    public R<Map<String, Object>> verifyDetail(@PathVariable Long id) {
        UserCoupon uc = userCouponMapper.selectById(id);
        if (uc == null || uc.getStatus() == null || uc.getStatus() != 1) {
            return R.fail("记录不存在或未核销");
        }
        Coupon c = mapper.selectById(uc.getCouponId());
        BizOrder o = uc.getOrderId() != null ? orderMapper.selectById(uc.getOrderId()) : null;
        Map<String, Object> m = new LinkedHashMap<>();
//        核销方式
        m.put("verifyTypeLabel", "订单支付核销");
        m.put("verifyRemark", "用户下单并使用本券支付成功后，系统自动核销并绑定订单。");
//优惠卷详情
        m.put("userCoupon", uc);
//        优惠券模板信息
        m.put("coupon", c);
//        关联的订单信息
        m.put("order", o);
//         订单状态文字（比如：已支付、已完成）
        m.put("orderStatusLabel", o == null ? "" : OrderStatus.labelOf(o.getStatus()));
//        核销类型
        m.put("verifyType", "ORDER_PAY");

        return R.ok(m);
    }

    @PostMapping
    public R<?> save(@RequestBody Coupon c) {
        if (c.getId() == null) {
            if (c.getRemainCount() == null) c.setRemainCount(c.getTotalCount());
            mapper.insert(c);
        } else {
            mapper.updateById(c);
        }
        return R.ok();
    }

    @DeleteMapping("/{id}")
    public R<?> del(@PathVariable Long id) {
        mapper.deleteById(id);
        stockRedisService.removeFromCache(id);
        return R.ok();
    }
}
