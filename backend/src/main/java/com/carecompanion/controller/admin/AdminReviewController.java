package com.carecompanion.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.BizProvider;
import com.carecompanion.entity.BizReview;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.mapper.BizReviewMapper;
import com.carecompanion.service.ReviewDisplayService;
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
import java.util.List;
import java.util.stream.Collectors;

/**
 * 评论管理
 */
@RestController
@RequestMapping("/admin/review")
@RequiredArgsConstructor
public class AdminReviewController {

    private final BizReviewMapper reviewMapper;
    private final BizOrderMapper orderMapper;
    private final BizProviderMapper providerMapper;
    private final ReviewDisplayService reviewDisplayService;

    @GetMapping("/page")
    public R<?> page(@RequestParam(required = false) Long providerId,
                     @RequestParam(required = false) String providerKeyword,
                     @RequestParam(required = false) Long orderId,
                     @RequestParam(required = false) String orderNo,
                     @RequestParam(required = false) Integer minScore,
                     @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime beginTime,
                     @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
                     @RequestParam(defaultValue = "1") int page,
                     @RequestParam(defaultValue = "14") int size) {
        Page<BizReview> p = reviewMapper.selectPage(new Page<>(page, size),
                buildQuery(providerId, providerKeyword, orderId, orderNo, minScore, beginTime, endTime));
        reviewDisplayService.enrich(p.getRecords());
        return R.ok(p);
    }

    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public void exportCsv(@RequestParam(required = false) Long providerId,
                          @RequestParam(required = false) String providerKeyword,
                          @RequestParam(required = false) Long orderId,
                          @RequestParam(required = false) String orderNo,
                          @RequestParam(required = false) Integer minScore,
                          @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime beginTime,
                          @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
//                          @RequestParam(defaultValue = "5000") int limit,
                          HttpServletResponse response) throws IOException {
//        int lim = Math.min(Math.max(limit, 1), 20000);
        LambdaQueryWrapper<BizReview> q = buildQuery(providerId, providerKeyword, orderId, orderNo, minScore, beginTime, endTime);
//        q.last("LIMIT " + lim);
        List<BizReview> list = reviewMapper.selectList(q);
        reviewDisplayService.enrich(list);

        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"reviews-export.csv\"");

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        PrintWriter w = response.getWriter();
        w.write('\uFEFF');
        w.println("ID,订单ID,订单号,用户手机,用户昵称,服务者姓名,服务者手机,评分,内容,时间");
        for (BizReview r : list) {
            w.print(r.getId());
            w.print(',');
            w.print(r.getOrderId() == null ? "" : r.getOrderId());
            w.print(',');
            w.print(csv(r.getOrderNo()));
            w.print(',');
            w.print(csv(r.getUserPhone()));
            w.print(',');
            w.print(csv(r.getUserNickname()));
            w.print(',');
            w.print(csv(r.getProviderName()));
            w.print(',');
            w.print(csv(r.getProviderPhone()));
            w.print(',');
            w.print(r.getScore() == null ? "" : r.getScore());
            w.print(',');
            w.print(csv(r.getContent()));
            w.print(',');
            w.println(r.getCreateTime() == null ? "" : csv(r.getCreateTime().format(fmt)));
        }
        w.flush();
    }

    private LambdaQueryWrapper<BizReview> buildQuery(Long providerId, String providerKeyword, Long orderId, String orderNo,
                                                     Integer minScore, LocalDateTime beginTime, LocalDateTime endTime) {
        LambdaQueryWrapper<BizReview> q = new LambdaQueryWrapper<BizReview>().orderByDesc(BizReview::getCreateTime);
        if (providerKeyword != null && !providerKeyword.isBlank()) {
            String k = providerKeyword.trim();
            List<Long> pids = providerMapper.selectList(new LambdaQueryWrapper<BizProvider>()
                            .and(w -> w.like(BizProvider::getPhone, k).or().like(BizProvider::getRealName, k)))
                    .stream().map(BizProvider::getId).collect(Collectors.toList());
            if (pids.isEmpty()) {
                q.eq(BizReview::getProviderId, -1L);
            } else {
                q.in(BizReview::getProviderId, pids);
            }
        } else if (providerId != null) {
            q.eq(BizReview::getProviderId, providerId);
        }
        Long resolvedOrderId = orderId;
        if (orderNo != null && !orderNo.isBlank()) {
            BizOrder ord = orderMapper.selectOne(new LambdaQueryWrapper<BizOrder>().eq(BizOrder::getOrderNo, orderNo.trim()));
            resolvedOrderId = ord != null ? ord.getId() : -1L;
        }
        if (resolvedOrderId != null) {
            q.eq(BizReview::getOrderId, resolvedOrderId);
        }
        if (minScore != null) {
            q.ge(BizReview::getScore, minScore);
        }
        if (beginTime != null) {
            q.ge(BizReview::getCreateTime, beginTime);
        }
        if (endTime != null) {
            q.le(BizReview::getCreateTime, endTime);
        }
        return q;
    }

    private static String csv(String s) {
        if (s == null || s.isEmpty()) {
            return s == null ? "" : s;
        }
        boolean need = s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0;
        String t = s.replace("\"", "\"\"");
        return need ? "\"" + t + "\"" : t;
    }
}
