package com.carecompanion.controller.client;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.Faq;
import com.carecompanion.mapper.FaqMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/client/faq")
@RequiredArgsConstructor
public class ClientFaqController {
    private final FaqMapper faqMapper;

    @GetMapping("/list")
    public R<List<Faq>> list() {
        return R.ok(faqMapper.selectList(new LambdaQueryWrapper<Faq>().orderByAsc(Faq::getSortOrder)));
    }
}
