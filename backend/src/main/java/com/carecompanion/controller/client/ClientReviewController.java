package com.carecompanion.controller.client;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.BizReview;
import com.carecompanion.mapper.BizReviewMapper;
import com.carecompanion.service.OrderService;
import com.carecompanion.service.ReviewDisplayService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户端：待评价订单、评价列表/详情、评价统计。
 */
@RestController
@RequestMapping("/client/review")
@RequiredArgsConstructor
public class ClientReviewController {

    private final OrderService orderService;
    private final BizReviewMapper reviewMapper;
    private final ReviewDisplayService reviewDisplayService;

    private Long uid(Authentication a) {
        return (Long) a.getPrincipal();
    }

    @GetMapping("/stats")
    public R<Map<String, Object>> stats(Authentication auth) {
        Long userId = uid(auth);
        long pending = orderService.countPendingReviewForUser(userId);
        long submitted = reviewMapper.countByUserId(userId);
        BigDecimal avg = reviewMapper.avgScoreByUserId(userId);
        Map<String, Object> m = new HashMap<>();
        m.put("pendingCount", pending);
        m.put("submittedCount", submitted);
        m.put("avgScore", avg == null ? null : avg.setScale(2, RoundingMode.HALF_UP));

        Map<String, Long> scoreDist = new LinkedHashMap<>();
        for (int s = 1; s <= 5; s++) {
            scoreDist.put(String.valueOf(s), 0L);
        }
        List<Map<String, Object>> scoreRows = reviewMapper.countGroupByScoreForUser(userId);
        if (scoreRows != null) {
            for (Map<String, Object> row : scoreRows) {
                Object sc = row.get("score");
                Object c = row.get("cnt");
                if (sc == null || c == null) {
                    continue;
                }
                int si = sc instanceof Number ? ((Number) sc).intValue() : Integer.parseInt(String.valueOf(sc));
                long cn = c instanceof Number ? ((Number) c).longValue() : 0L;
                if (si >= 1 && si <= 5) {
                    scoreDist.put(String.valueOf(si), cn);
                }
            }
        }
        m.put("scoreDistribution", scoreDist);
        return R.ok(m);
    }

    @GetMapping("/pending-page")
    public R<?> pendingPage(Authentication auth,
                            @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "10") int size) {
        return R.ok(orderService.pagePendingReviewForUser(uid(auth), page, size));
    }

    @GetMapping("/list")
    public R<?> list(Authentication auth,
                     @RequestParam(defaultValue = "1") int page,
                     @RequestParam(defaultValue = "10") int size) {
        LambdaQueryWrapper<BizReview> q = new LambdaQueryWrapper<BizReview>()
                .eq(BizReview::getUserId, uid(auth))
                .orderByDesc(BizReview::getCreateTime);
        IPage<BizReview> p = reviewMapper.selectPage(new Page<>(page, size), q);
        reviewDisplayService.enrich(p.getRecords());
        return R.ok(p);
    }

    @GetMapping("/detail/{id}")
    public R<BizReview> detail(Authentication auth, @PathVariable Long id) {
        BizReview r = reviewMapper.selectById(id);
        if (r == null || !r.getUserId().equals(uid(auth))) {
            return R.fail("评价不存在");
        }
        reviewDisplayService.enrich(Collections.singletonList(r));
        return R.ok(r);
    }
}
