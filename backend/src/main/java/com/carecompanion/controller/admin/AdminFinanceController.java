package com.carecompanion.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.BizProvider;
import com.carecompanion.entity.BizUser;
import com.carecompanion.entity.PaymentRecord;
import com.carecompanion.entity.ProviderWithdrawal;
import com.carecompanion.entity.RefundRecord;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.mapper.BizUserMapper;
import com.carecompanion.mapper.PaymentRecordMapper;
import com.carecompanion.mapper.ProviderWithdrawalMapper;
import com.carecompanion.mapper.RefundRecordMapper;
import com.carecompanion.service.RefundExecuteService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 财务管理
 */
@RestController
@RequestMapping("/admin/finance")
@RequiredArgsConstructor
public class AdminFinanceController {

    private final PaymentRecordMapper paymentMapper;
    private final RefundRecordMapper refundMapper;
    private final ProviderWithdrawalMapper withdrawalMapper;
    private final BizOrderMapper orderMapper;
    private final BizUserMapper userMapper;
    private final BizProviderMapper providerMapper;
    private final RefundExecuteService refundExecuteService;

    @GetMapping("/payments")
    public R<?> payments(@RequestParam(required = false) Integer status,
                         @RequestParam(required = false) String orderNo,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
                         @RequestParam(defaultValue = "1") int page,
                         @RequestParam(defaultValue = "9") int size) {
        LambdaQueryWrapper<PaymentRecord> q = new LambdaQueryWrapper<PaymentRecord>().orderByDesc(PaymentRecord::getCreateTime);
        if (status != null) q.eq(PaymentRecord::getStatus, status);
        if (orderNo != null && !orderNo.isBlank()) q.like(PaymentRecord::getOrderNo, orderNo.trim());
        if (beginDate != null) {
            q.ge(PaymentRecord::getCreateTime, beginDate.atStartOfDay());
        }
        if (endDate != null) {
            q.lt(PaymentRecord::getCreateTime, endDate.plusDays(1).atStartOfDay());
        }
        Page<PaymentRecord> p = paymentMapper.selectPage(new Page<>(page, size), q);
        //补上名字\头像
        fillPaymentPayerFields(p.getRecords());
        return R.ok(p);
    }

    @GetMapping(value = "/payments/export", produces = "text/csv;charset=UTF-8")
    public void exportPayments(@RequestParam(required = false) Integer status,
                               @RequestParam(required = false) String orderNo,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
                               @RequestParam(defaultValue = "8000") int limit,
                               HttpServletResponse response) throws IOException {
        int lim = Math.min(Math.max(limit, 1), 20000);
        LambdaQueryWrapper<PaymentRecord> q = new LambdaQueryWrapper<PaymentRecord>().orderByDesc(PaymentRecord::getCreateTime);
        if (status != null) {
            q.eq(PaymentRecord::getStatus, status);
        }
        if (orderNo != null && !orderNo.isBlank()) {
            q.like(PaymentRecord::getOrderNo, orderNo.trim());
        }
        if (beginDate != null) {
            q.ge(PaymentRecord::getCreateTime, beginDate.atStartOfDay());
        }
        if (endDate != null) {
            q.lt(PaymentRecord::getCreateTime, endDate.plusDays(1).atStartOfDay());
        }
        q.last("LIMIT " + lim);
        List<PaymentRecord> list = paymentMapper.selectList(q);
        fillPaymentPayerFields(list);

        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"payments-export.csv\"");

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        PrintWriter w = response.getWriter();
        w.write('\uFEFF');
        w.println("ID,订单ID,订单号,支付人,支付人头像,金额,渠道,交易号,状态,时间");
        for (PaymentRecord p : list) {
            w.print(p.getId());
            w.print(',');
            w.print(p.getOrderId());
            w.print(',');
            w.print(csv(p.getOrderNo()));
            w.print(',');
            w.print(csv(p.getPayerNickname()));
            w.print(',');
            w.print(csv(p.getPayerAvatar()));
            w.print(',');
            w.print(p.getAmount() == null ? "" : p.getAmount().toPlainString());
            w.print(',');
            w.print(csv(p.getChannel()));
            w.print(',');
            w.print(csv(p.getTradeNo()));
            w.print(',');
            w.print(payStatusLabel(p.getStatus()));
            w.print(',');
            w.println(p.getCreateTime() == null ? "" : csv(p.getCreateTime().format(fmt)));
        }
        w.flush();
    }

    /**
     *
     * @param rows
     */
    private void fillPaymentPayerFields(List<PaymentRecord> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Set<Long> orderIds = new HashSet<>();
        for (PaymentRecord pr : rows) {
            if (pr.getOrderId() != null) {
                orderIds.add(pr.getOrderId());
            }
        }
        if (orderIds.isEmpty()) {
            return;
        }
        List<BizOrder> orders = orderMapper.selectBatchIds(new ArrayList<>(orderIds));
        Map<Long, BizOrder> orderMap = orders.stream().collect(Collectors.toMap(BizOrder::getId, o -> o, (a, b) -> a));
        Set<Long> userIds = new HashSet<>();
        for (BizOrder o : orders) {
            if (o.getUserId() != null) {
                userIds.add(o.getUserId());
            }
        }
        if (userIds.isEmpty()) {
            return;
        }
        List<BizUser> users = userMapper.selectBatchIds(new ArrayList<>(userIds));
        Map<Long, BizUser> userMap = users.stream().collect(Collectors.toMap(BizUser::getId, u -> u, (a, b) -> a));
        for (PaymentRecord pr : rows) {
            if (pr.getOrderId() == null) {
                continue;
            }
            BizOrder o = orderMap.get(pr.getOrderId());
            if (o == null || o.getUserId() == null) {
                continue;
            }
            BizUser u = userMap.get(o.getUserId());
            if (u == null) {
                continue;
            }
            String nick = u.getNickname();
            if (nick != null && !nick.isBlank()) {
                pr.setPayerNickname(nick);
            } else {
                pr.setPayerNickname(u.getPhone() != null ? u.getPhone() : "");
            }
            pr.setPayerAvatar(u.getAvatar());
        }
    }


    /**
     * 退款列表
     *
     * @param status
     * @param orderId
     * @param orderNo
     * @param page
     * @param size
     * @return
     */
    @GetMapping("/refunds")
    public R<?> refunds(@RequestParam(required = false) Integer status,
                        @RequestParam(required = false) Long orderId,
                        @RequestParam(required = false) String orderNo,
                        @RequestParam(defaultValue = "1") int page,
                        @RequestParam(defaultValue = "13") int size) {
        LambdaQueryWrapper<RefundRecord> q = new LambdaQueryWrapper<RefundRecord>().orderByDesc(RefundRecord::getCreateTime);
        if (status != null) q.eq(RefundRecord::getStatus, status);
        Long oid = orderId;
        if (orderNo != null && !orderNo.isBlank()) {
            BizOrder ord = orderMapper.selectOne(new LambdaQueryWrapper<BizOrder>().eq(BizOrder::getOrderNo, orderNo.trim()));
            oid = ord != null ? ord.getId() : -1L;
        }
        if (oid != null) q.eq(RefundRecord::getOrderId, oid);
        Page<RefundRecord> p = refundMapper.selectPage(new Page<>(page, size), q);
//         仅取退款的订单且退款记录补上订单号
        fillRefundDisplayFields(p.getRecords());
        return R.ok(p);
    }


    private void fillRefundDisplayFields(List<RefundRecord> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        for (RefundRecord r : rows) {
            if (r.getOrderId() == null) {
                continue;
            }
            BizOrder o = orderMapper.selectById(r.getOrderId());
            if (o != null) {
                r.setOrderNo(o.getOrderNo());
            }
        }
    }

    @GetMapping(value = "/refunds/export", produces = "text/csv;charset=UTF-8")
    public void exportRefunds(@RequestParam(required = false) Integer status,
                              @RequestParam(required = false) Long orderId,
                              @RequestParam(required = false) String orderNo,
                              @RequestParam(defaultValue = "8000") int limit,
                              HttpServletResponse response) throws IOException {
        int lim = Math.min(Math.max(limit, 1), 20000);
        LambdaQueryWrapper<RefundRecord> q = new LambdaQueryWrapper<RefundRecord>().orderByDesc(RefundRecord::getCreateTime);
        if (status != null) {
            q.eq(RefundRecord::getStatus, status);
        }
        Long oid = orderId;
        if (orderNo != null && !orderNo.isBlank()) {
            BizOrder ord = orderMapper.selectOne(new LambdaQueryWrapper<BizOrder>().eq(BizOrder::getOrderNo, orderNo.trim()));
            oid = ord != null ? ord.getId() : -1L;
        }
        if (oid != null) {
            q.eq(RefundRecord::getOrderId, oid);
        }
        q.last("LIMIT " + lim);
        List<RefundRecord> list = refundMapper.selectList(q);

        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"refunds-export.csv\"");

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        PrintWriter w = response.getWriter();
        w.write('\uFEFF');
        w.println("ID,订单ID,金额,原因,状态,审核备注,创建时间");
        for (RefundRecord r : list) {
            w.print(r.getId());
            w.print(',');
            w.print(r.getOrderId());
            w.print(',');
            w.print(r.getAmount() == null ? "" : r.getAmount().toPlainString());
            w.print(',');
            w.print(csv(r.getReason()));
            w.print(',');
            w.print(refundStatusLabel(r.getStatus()));
            w.print(',');
            w.print(csv(r.getAuditRemark()));
            w.print(',');
            w.println(r.getCreateTime() == null ? "" : csv(r.getCreateTime().format(fmt)));
        }
        w.flush();
    }

    /**
     * 退款审核
     * 1=同意并执行退款 2=拒绝
     */
    @PostMapping("/refund/audit/{id}")
    public R<?> auditRefund(@PathVariable Long id, @RequestParam int status, @RequestParam(required = false) String remark) {
        if (status == 1) {
            // 执行退款
            RefundExecuteService.RefundResult r = refundExecuteService.approveAndRefund(id);
            if (!r.isSuccess()) {
                return R.fail(r.getMessage());
            }
        } else if (status == 2) {
            // 拒绝
            refundExecuteService.rejectRefund(id, remark == null ? "" : remark);
        }
        return R.ok();
    }

    @GetMapping("/withdrawals")
    public R<?> withdrawals(@RequestParam(required = false) Integer status,
                            @RequestParam(required = false) Long providerId,
                            @RequestParam(required = false) String providerKeyword,
                            @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "10") int size) {
        Page<ProviderWithdrawal> p = withdrawalMapper.selectPage(new Page<>(page, size),
                withdrawalQuery(status, providerId, providerKeyword));
//           补充 服务者姓名 手机号
        fillWithdrawalDisplayFields(p.getRecords());
        return R.ok(p);
    }

    private void fillWithdrawalDisplayFields(List<ProviderWithdrawal> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        for (ProviderWithdrawal w : rows) {
            if (w.getProviderId() == null) {
                continue;
            }
            BizProvider pv = providerMapper.selectById(w.getProviderId());
            if (pv != null) {
                w.setProviderName(pv.getRealName());
                w.setProviderPhone(pv.getPhone());
            }
        }
    }

    @GetMapping(value = "/withdrawals/export", produces = "text/csv;charset=UTF-8")
    public void exportWithdrawals(@RequestParam(required = false) Integer status,
                                  @RequestParam(required = false) Long providerId,
                                  @RequestParam(required = false) String providerKeyword,
                                  @RequestParam(defaultValue = "8000") int limit,
                                  HttpServletResponse response) throws IOException {
        int lim = Math.min(Math.max(limit, 1), 20000);
        LambdaQueryWrapper<ProviderWithdrawal> q = withdrawalQuery(status, providerId, providerKeyword);
        q.last("LIMIT " + lim);
        List<ProviderWithdrawal> list = withdrawalMapper.selectList(q);
        //UTF-8编码
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"withdrawals-export.csv\"");

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        PrintWriter w = response.getWriter();
//        UTF-8 BOM头，打开不乱吗
        w.write('\uFEFF');
        w.println("ID,服务者ID,金额,户名,账号,状态,备注,申请时间");
        for (ProviderWithdrawal x : list) {
            w.print(x.getId());
            w.print(',');
            w.print(x.getProviderId());
            w.print(',');
            w.print(x.getAmount() == null ? "" : x.getAmount().toPlainString());
            w.print(',');
            w.print(csv(x.getAccountName()));
            w.print(',');
            w.print(csv(x.getAccountNo()));
            w.print(',');
            w.print(withdrawalStatusLabel(x.getStatus()));
            w.print(',');
            w.print(csv(x.getRemark()));
            w.print(',');
            w.println(x.getCreateTime() == null ? "" : csv(x.getCreateTime().format(fmt)));
        }
        w.flush();
    }

    @PostMapping("/withdrawal/audit/{id}")
    public R<?> auditWithdraw(@PathVariable Long id, @RequestParam int status) {
        ProviderWithdrawal w = withdrawalMapper.selectById(id);
        if (w == null) {
            return R.fail("提现申请不存在");
        }
        if (w.getStatus() == null || w.getStatus() != 0) {
            return R.fail("仅待审记录可审核");
        }
        if (status != 2 && status != 3) {
            return R.fail("仅支持拒绝(2)或已打款(3)");
        }

        w.setStatus(status);
        withdrawalMapper.updateById(w);
        return R.ok();
    }

    @GetMapping("/summary")
    public R<Map<String, Object>> summary() {
        BigDecimal pay = paymentMapper.selectList(new LambdaQueryWrapper<PaymentRecord>().eq(PaymentRecord::getStatus, 1))
                .stream().map(PaymentRecord::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> m = new HashMap<>();
        m.put("totalPayment", pay);
        return R.ok(m);
    }

    //    按日，查询这段时间内    每天的收款总额 + 总收款
    @GetMapping("/summary/daily")
    public R<Map<String, Object>> dailyPaySummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "30") int days) {
        Map<String, Object> m = new HashMap<>();
        List<Map<String, Object>> rows;
        if (beginDate != null && endDate != null) {
            if (endDate.isBefore(beginDate)) {
                return R.fail("结束日期不能早于开始日期");
            }
            long spanDays = ChronoUnit.DAYS.between(beginDate, endDate) + 1;
            if (spanDays > 366) {
                return R.fail("日汇总区间不能超过366天");
            }
//            开始、结束时间
            LocalDateTime b = beginDate.atStartOfDay();
            LocalDateTime endExclusive = endDate.plusDays(1).atStartOfDay();
//            根据开始 结束时间查询付款金额  按天统计，查询 开始日期-结束日期 区间
//            日期、金额、数量
            rows = paymentMapper.dailyPaySummaryRange(b, endExclusive);

            m.put("beginDate", beginDate.toString());
            m.put("endDate", endDate.toString());
        } else {
            int d = Math.min(Math.max(days, 1), 366);
            LocalDateTime since = LocalDateTime.now().minusDays(d).toLocalDate().atStartOfDay();
//按天统计，从指定月份 到现在
            rows = paymentMapper.dailyPaySummarySince(since);
            m.put("days", d);
        }
        BigDecimal total = sumPayAmountRows(rows);
        m.put("rows", rows);
        m.put("totalPayAmount", total);
        return R.ok(m);
    }

    /**
     * 按月成功支付汇总（自然月）
     */
    @GetMapping("/summary/monthly")
    public R<Map<String, Object>> monthlyPaySummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "24") int months) {
        Map<String, Object> m = new HashMap<>();
        List<Map<String, Object>> rows;
        if (beginDate != null && endDate != null) {
            if (endDate.isBefore(beginDate)) {
                return R.fail("结束日期不能早于开始日期");
            }
            if (ChronoUnit.DAYS.between(beginDate, endDate) > 3660) {
                return R.fail("月汇总区间不能超过约10年");
            }
            LocalDateTime b = beginDate.atStartOfDay();
            LocalDateTime endExclusive = endDate.plusDays(1).atStartOfDay();
            //按月统计，查询 开始月份-结束月份 区间
            rows = paymentMapper.monthlyPaySummaryRange(b, endExclusive);
            m.put("beginDate", beginDate.toString());
            m.put("endDate", endDate.toString());
        } else {
            int mo = Math.min(Math.max(months, 1), 120);
            LocalDate first = LocalDate.now().minusMonths(mo).withDayOfMonth(1);
            LocalDateTime since = first.atStartOfDay();
            rows = paymentMapper.monthlyPaySummarySince(since);
            m.put("months", mo);
        }

        BigDecimal total = sumPayAmountRows(rows);
        m.put("rows", rows);
        m.put("totalPayAmount", total);
        return R.ok(m);
    }

    /**
     * 按年成功支付汇总
     */
    @GetMapping("/summary/yearly")
    public R<Map<String, Object>> yearlyPaySummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "5") int years) {
        Map<String, Object> m = new HashMap<>();
        List<Map<String, Object>> rows;
        if (beginDate != null && endDate != null) {
            if (endDate.isBefore(beginDate)) {
                return R.fail("结束日期不能早于开始日期");
            }
            if (ChronoUnit.DAYS.between(beginDate, endDate) > 365 * 25) {
                return R.fail("年汇总区间不能超过25年");
            }
            LocalDateTime b = beginDate.atStartOfDay();
            LocalDateTime endExclusive = endDate.plusDays(1).atStartOfDay();
            //按年统计，查询 开始年份-结束年份 区间
            rows = paymentMapper.yearlyPaySummaryRange(b, endExclusive);
            m.put("beginDate", beginDate.toString());
            m.put("endDate", endDate.toString());
        } else {
            int y = Math.min(Math.max(years, 1), 20);
            LocalDateTime since = LocalDate.now().minusYears(y).withDayOfYear(1).atStartOfDay();
            rows = paymentMapper.yearlyPaySummarySince(since);
            m.put("years", y);
        }
        BigDecimal total = sumPayAmountRows(rows);
        m.put("rows", rows);
        m.put("totalPayAmount", total);
        return R.ok(m);
    }

    /**
     * 按天成功支付汇总
     */
    private static BigDecimal sumPayAmountRows(List<Map<String, Object>> rows) {
        BigDecimal total = BigDecimal.ZERO;
        if (rows == null) {
            return total;
        }
        for (Map<String, Object> r : rows) {
            Object a = r.get("payAmount");
            if (a instanceof BigDecimal) {
                total = total.add((BigDecimal) a);
            } else if (a instanceof Number) {
                total = total.add(BigDecimal.valueOf(((Number) a).doubleValue()));
            }
        }
        return total;
    }


    private static String csv(String s) {
        if (s == null || s.isEmpty()) {
            return s == null ? "" : s;
        }
        boolean need = s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0;
        String t = s.replace("\"", "\"\"");
        return need ? "\"" + t + "\"" : t;
    }

    private static String payStatusLabel(Integer ps) {
        if (ps == null) {
            return "";
        }
        if (ps == 0) {
            return "待支付";
        }
        if (ps == 1) {
            return "成功";
        }
        if (ps == 2) {
            return "失败";
        }
        return String.valueOf(ps);
    }

    private static String refundStatusLabel(Integer s) {
        if (s == null) {
            return "";
        }
        if (s == 0) {
            return "待审";
        }
        if (s == 1) {
            return "已通过";
        }
        if (s == 2) {
            return "已拒绝";
        }
        if (s == 3) {
            return "已完成";
        }
        if (s == RefundExecuteService.STATUS_REFUND_FAILED) {
            return "退款失败";
        }
        return String.valueOf(s);
    }

    private LambdaQueryWrapper<ProviderWithdrawal> withdrawalQuery(Integer status, Long providerId, String providerKeyword) {
        LambdaQueryWrapper<ProviderWithdrawal> q = new LambdaQueryWrapper<ProviderWithdrawal>().orderByDesc(ProviderWithdrawal::getCreateTime);
        if (status != null) {
            q.eq(ProviderWithdrawal::getStatus, status);
        }
        if (providerKeyword != null && !providerKeyword.isBlank()) {
            String k = providerKeyword.trim();
            List<Long> ids = providerMapper.selectList(new LambdaQueryWrapper<BizProvider>()
                            .and(w -> w.like(BizProvider::getPhone, k).or().like(BizProvider::getRealName, k)))
                    .stream().map(BizProvider::getId).collect(Collectors.toList());
            if (ids.isEmpty()) {
                q.eq(ProviderWithdrawal::getProviderId, -1L);
            } else {
                q.in(ProviderWithdrawal::getProviderId, ids);
            }
        } else if (providerId != null) {
            q.eq(ProviderWithdrawal::getProviderId, providerId);
        }
        return q;
    }

    private static String withdrawalStatusLabel(Integer s) {
        if (s == null) {
            return "";
        }
        if (s == 0) {
            return "待审";
        }
        if (s == 1) {
            return "通过";
        }
        if (s == 2) {
            return "拒绝";
        }
        if (s == 3) {
            return "已打款";
        }
        return String.valueOf(s);
    }
}
