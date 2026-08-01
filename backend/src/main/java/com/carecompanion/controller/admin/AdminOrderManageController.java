package com.carecompanion.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.common.constants.OrderStatus;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.BizProvider;
import com.carecompanion.entity.BizUser;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.mapper.BizUserMapper;
import com.carecompanion.service.AdminOrderOpsService;
import com.carecompanion.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 订单管理
 */
@RestController
@RequestMapping("/admin/order")
@RequiredArgsConstructor
public class AdminOrderManageController {
    private final BizOrderMapper mapper;
    private final BizUserMapper userMapper;
    private final BizProviderMapper providerMapper;
    private final AdminOrderOpsService ops;
    private final OrderService orderService;

    @GetMapping("/page")
    public R<?> page(@RequestParam(required = false) String orderNo,
                     @RequestParam(required = false) Integer status,
                     @RequestParam(required = false) Long userId,
                     @RequestParam(required = false) String userPhone,
                     @RequestParam(required = false) String serviceCity,
                     @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime beginTime,
                     @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
                     @RequestParam(defaultValue = "1") int page,
                     @RequestParam(defaultValue = "14") int size) {
        LambdaQueryWrapper<BizOrder> q = buildQuery(orderNo, status, serviceCity, beginTime, endTime);
        if (userId != null) {
            q.eq(BizOrder::getUserId, userId);
        } else {
            List<Long> userIds = resolveUserIdsByPhone(userPhone);

            if (userIds != null && userIds.isEmpty()) {
                Page<BizOrder> empty = new Page<>(page, size, 0);
                empty.setRecords(Collections.emptyList());
                return R.ok(empty);
            }
            if (userIds != null) {
                q.in(BizOrder::getUserId, userIds);
            }
        }
        Page<BizOrder> p = mapper.selectPage(new Page<>(page, size), q);
        fillOrderDisplayFields(p.getRecords());
        return R.ok(p);
    }

    /**
     * 订单数据分析：时间窗内订单总量、状态分布、实付金额、按日趋势、地域分布
     *
     */
    @GetMapping("/analytics")
    public R<Map<String, Object>> analytics(@RequestParam(defaultValue = "30") int days) {
        int d = Math.min(Math.max(days, 1), 366);

        LocalDateTime since = LocalDateTime.now().minusDays(d);
        Map<String, Object> out = new LinkedHashMap<>();
//        统计订单数量
        long totalOrders = mapper.countOrdersCreatedSince(since);
//成功支付订单数量
        long paidOrders = mapper.countPaidOrdersSince(since);
//        支付总金额
        BigDecimal totalPay = mapper.sumPaidAmountSince(since);
        if (totalPay == null) {
            totalPay = BigDecimal.ZERO;
        }
        out.put("days", d);
        out.put("totalOrders", totalOrders);
        out.put("paidOrderCount", paidOrders);
        out.put("totalPayAmount", totalPay);
        out.put("avgPayAmount", paidOrders <= 0 ? null
                : totalPay.divide(BigDecimal.valueOf(paidOrders), 2, RoundingMode.HALF_UP));
//        初始化各状态订单map
        Map<String, Long> statusDist = new LinkedHashMap<>();
        for (int st = 0; st <= 7; st++) {
            statusDist.put(String.valueOf(st), 0L);
        }
//        统计各订单状态的数量
        for (Map<String, Object> row : mapper.countGroupByStatusSince(since)) {
            Object st = row.get("status");
            if (st == null) {
                continue;
            }
            int code = st instanceof Number ? ((Number) st).intValue() : Integer.parseInt(String.valueOf(st));
            Object cnt = row.get("cnt");
            long n = cnt instanceof Number ? ((Number) cnt).longValue() : 0L;
            if (code >= 0 && code <= 7) {
                statusDist.put(String.valueOf(code), n);
            }
        }
//        订单状态分布（状态：数量）
        out.put("statusDistribution", statusDist);
//        按天分组统计订单数据   统计指定时间范围内，每天的总订单数、已支付订单数和已支付金额，并按日期排序返回。
        out.put("volumeByDay", mapper.ordersVolumeByDaySince(since));
//          按城市分组订单数量，取前16
        out.put("ordersByCity", mapper.countGroupByServiceCitySince(since));
        return R.ok(out);
    }

    //根据用户ID与服务人员ID找到对应用户姓名与服务人员姓名
    private void fillOrderDisplayFields(List<BizOrder> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        for (BizOrder o : rows) {
            if (o.getUserId() != null) {
                BizUser u = userMapper.selectById(o.getUserId());
                if (u != null) {
                    o.setUserPhone(u.getPhone());
                    o.setUserNickname(u.getNickname());
                }
            }
            if (o.getProviderId() != null) {
                BizProvider pv = providerMapper.selectById(o.getProviderId());
                if (pv != null) {
                    o.setProviderName(pv.getRealName());
                }
            }
        }

    }

    /**
     * 导出订单 CSV（UTF-8 BOM，便于 Excel 打开）
     */
    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public void exportCsv(@RequestParam(required = false) String orderNo,
                          @RequestParam(required = false) Integer status,
                          @RequestParam(required = false) Long userId,
                          @RequestParam(required = false) String userPhone,
                          @RequestParam(required = false) String serviceCity,
                          @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime beginTime,
                          @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
//                          @RequestParam(defaultValue = "3000") int limit,
                          HttpServletResponse response) throws IOException {
//        int lim = Math.min(Math.max(limit, 1), 10000);
        LambdaQueryWrapper<BizOrder> q = buildQuery(orderNo, status, serviceCity, beginTime, endTime);
        if (userId != null) {
            q.eq(BizOrder::getUserId, userId);
        } else {
            List<Long> userIds = resolveUserIdsByPhone(userPhone);
            //            集合是空
            if (userIds != null && userIds.isEmpty()) {
                //            直接返回空CSV文件
                // 设置响应内容用 UTF-8 编码（防止中文乱码）
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                // 设置CSV 文件类型，编码 UTF-8
                response.setContentType("text/csv;charset=UTF-8");
                // 设置浏览器下载名称 orders-export.csv
                response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"orders-export.csv\"");
                //输出笔
                PrintWriter w = response.getWriter();
                // UTF-8 BOM头，打开不乱码
                w.write('\uFEFF');
                // CSV表头
                w.println("订单号,状态,支付状态,实付金额,用户ID,服务人员ID,城市,医院,创建时间");
                // 把内容刷给浏览器
                w.flush();
                return;
            }
            if (userIds != null) {
                q.in(BizOrder::getUserId, userIds);
            }
        }
        //q.last("LIMIT " + lim);
        List<BizOrder> list = mapper.selectList(q);
        // 设置响应内容用 UTF-8 编码（防止中文乱码）
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        // 设置CSV 文件类型，编码 UTF-8
        response.setContentType("text/csv;charset=UTF-8");
        // 设置浏览器下载名称 orders-export.csv
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"orders-export.csv\"");
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        //输出笔
        PrintWriter w = response.getWriter();
        // UTF-8 BOM头，打开不乱码
        w.write('\uFEFF');
        // CSV表头
        w.println("订单号,状态,支付状态,实付金额,用户ID,服务人员ID,城市,医院,创建时间");
        for (BizOrder o : list) {
            w.print(csv(o.getOrderNo()));
            w.print(',');
            w.print(csv(OrderStatus.labelOf(o.getStatus())));
            w.print(',');
            w.print(csv(payLabel(o.getPayStatus())));
            w.print(',');
            w.print(o.getPayAmount() == null ? "" : o.getPayAmount().toPlainString());
            w.print(',');
            w.print(o.getUserId() == null ? "" : Long.toString(o.getUserId()));
            w.print(',');
            w.print(o.getProviderId() == null ? "" : Long.toString(o.getProviderId()));
            w.print(',');
            w.print(csv(o.getServiceCity()));
            w.print(',');
            w.print(csv(o.getHospitalName()));
            w.print(',');
            w.print(o.getCreateTime() == null ? "" : csv(o.getCreateTime().format(fmt)));
            w.println();
        }
        // 把内容刷给浏览器
        w.flush();
    }

    private static String payLabel(Integer ps) {
        if (ps == null) {
            return "";
        }
        if (ps == 0) {
            return "未支付";
        }
        if (ps == 1) {
            return "已支付";
        }
        if (ps == 2) {
            return "已退款";
        }
        return String.valueOf(ps);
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
     * 获取订单详情
     *
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    public R<BizOrder> one(@PathVariable Long id) {
        BizOrder o = mapper.selectById(id);
        if (o != null) {
            //根据用户ID与服务人员ID找到对应用户姓名与服务人员姓名
            fillOrderDisplayFields(Collections.singletonList(o));
            //凭证列表
            orderService.attachProofListView(o);
            //判断是否有子项
            if ("{\"items\":[]}".equals(o.getServiceAddonSnapshot())) {
                o.setServiceAddonSnapshot(null);
            }
        }
        return R.ok(o);
    }

    @PostMapping("/{id}/to-pool")
    public R<?> toPool(@PathVariable Long id) {
        ops.pushToGrabPool(id);
        return R.ok();
    }

    /**
     * 更改订单状态
     *
     * @param id
     * @param status
     * @return
     */
    @PostMapping("/{id}/status")
    public R<?> status(@PathVariable Long id, @RequestParam int status) {
        ops.updateOrderStatus(id, status);
        return R.ok();
    }

    @PostMapping("/{id}/cancel")
    public R<?> cancel(@PathVariable Long id, @RequestParam(required = false) String reason) {
        orderService.cancelOrderAdmin(id, reason);
        return R.ok();
    }

    private List<Long> resolveUserIdsByPhone(String userPhone) {
        if (userPhone == null || userPhone.isBlank()) {
            return null;
        }
        return userMapper.selectList(new LambdaQueryWrapper<BizUser>().like(BizUser::getPhone, userPhone.trim()))
                .stream().map(BizUser::getId).collect(Collectors.toList());
    }

    private static LambdaQueryWrapper<BizOrder> buildQuery(String orderNo, Integer status, String serviceCity,
                                                           LocalDateTime beginTime, LocalDateTime endTime) {
        LambdaQueryWrapper<BizOrder> q = new LambdaQueryWrapper<BizOrder>().orderByDesc(BizOrder::getCreateTime);
        if (orderNo != null && !orderNo.isBlank()) {
            q.like(BizOrder::getOrderNo, orderNo);
        }
        if (status != null) {
            q.eq(BizOrder::getStatus, status);
        }
        if (serviceCity != null && !serviceCity.isBlank()) {
            q.eq(BizOrder::getServiceCity, serviceCity.trim());
        }
        if (beginTime != null) {
            q.ge(BizOrder::getCreateTime, beginTime);
        }
        if (endTime != null) {
            q.le(BizOrder::getCreateTime, endTime);
        }
        return q;
    }
}
