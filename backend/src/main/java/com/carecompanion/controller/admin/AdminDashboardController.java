package com.carecompanion.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.BizProvider;
import com.carecompanion.entity.BizUser;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.mapper.BizUserMapper;
import com.carecompanion.entity.PaymentRecord;
import com.carecompanion.mapper.PaymentRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端数据统计
 */
@RestController
@RequestMapping("/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final BizUserMapper userMapper;
    private final BizProviderMapper providerMapper;
    private final BizOrderMapper orderMapper;
    private final PaymentRecordMapper paymentMapper;

    /**
     * 数据统计，统计数据(今日订单统计、已完成订单数量、今日订单金额GMV、接单人员、总订单数量、成功接单率)
     *
     * @return
     */
    @GetMapping("/stats")
    public R<Map<String, Object>> stats() {
        Map<String, Object> m = new HashMap<>();
//        今日订单统计
        Long todayCount = orderMapper.selectCount(new LambdaQueryWrapper<BizOrder>()
                .apply("DATE(create_time) = CURDATE()"));
        m.put("todayOrderCount", todayCount);
        //已完成订单数量
        long completedOrderCount = orderMapper.selectCount(
                new LambdaQueryWrapper<BizOrder>().eq(BizOrder::getStatus, 5)
                        .apply("DATE(create_time) = CURDATE()")
        );
//        今日订单金额GMV
        BigDecimal todayPay = paymentMapper.selectList(new LambdaQueryWrapper<PaymentRecord>()
                        .eq(PaymentRecord::getStatus, 1)
                        .apply("DATE(create_time) = CURDATE()"))
                .stream()
                .map(PaymentRecord::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        m.put("todayPayAmount", todayPay);
        //接单人员
        long activeProviders = providerMapper.selectCount(
                new LambdaQueryWrapper<BizProvider>()
                        .eq(BizProvider::getStatus, 1)
                        .eq(BizProvider::getCertStatus, 1)
        );
        m.put("activeProviderCount", activeProviders);

//浮点数除法------成功接单率（已完成订单/今日总订单）
        BigDecimal completionRate = todayCount <= 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(completedOrderCount * 100.0 / todayCount).setScale(1, RoundingMode.HALF_UP);
        m.put("orderCompletionRate", completionRate);
        return R.ok(m);
    }

    /**
     * 近 7 日（含今天）每日订单数、新注册用户、今日流水金额
     */
    @GetMapping("/trends")
    public R<Map<String, Object>> trends() {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM-dd");
        List<String> labels = new ArrayList<>(7);   //X轴日期标签
        List<Long> orders = new ArrayList<>(7);     //新增订单
        List<Long> newUsers = new ArrayList<>(7);   //新增用户
        List<BigDecimal> payAmounts = new ArrayList<>(7);
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            labels.add(d.format(fmt));
            String day = d.toString();
            orders.add(orderMapper.selectCount(new LambdaQueryWrapper<BizOrder>()
                    .apply("DATE(create_time) = {0}", day)));
            newUsers.add(userMapper.selectCount(new LambdaQueryWrapper<BizUser>()
                    .apply("DATE(create_time) = {0}", day)));
            BigDecimal dayPay = paymentMapper.selectList(new LambdaQueryWrapper<PaymentRecord>()
                            .eq(PaymentRecord::getStatus, 1)
                            .apply("DATE(create_time) = {0}", day))
                    .stream()
                    .map(PaymentRecord::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            payAmounts.add(dayPay);
        }
        Map<String, Object> m = new HashMap<>();
        m.put("labels", labels);
        m.put("ordersPerDay", orders);
        m.put("newUsersPerDay", newUsers);
        m.put("payAmountPerDay", payAmounts);
        return R.ok(m);
    }
}
