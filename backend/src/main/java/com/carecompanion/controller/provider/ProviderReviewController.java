package com.carecompanion.controller.provider;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.BizReview;
import com.carecompanion.mapper.BizReviewMapper;
import com.carecompanion.service.ReviewDisplayService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 陪诊师评价
 */
@RestController
@RequestMapping("/provider/review")
@RequiredArgsConstructor
public class ProviderReviewController {
    private final BizReviewMapper reviewMapper;
    private final ReviewDisplayService reviewDisplayService;

    @GetMapping("/page")
    public R<?> page(Authentication auth,
                     @RequestParam(defaultValue = "1") int page,
                     @RequestParam(defaultValue = "10") int size) {
        Page<BizReview> p = reviewMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<BizReview>()
                        .eq(BizReview::getProviderId, (Long) auth.getPrincipal())
                        .orderByDesc(BizReview::getCreateTime));
        reviewDisplayService.enrich(p.getRecords());
        return R.ok(p);
    }
}
