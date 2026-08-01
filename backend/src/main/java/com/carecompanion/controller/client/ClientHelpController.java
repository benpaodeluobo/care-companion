package com.carecompanion.controller.client;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.HelpDocument;
import com.carecompanion.mapper.HelpDocumentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/client/help")
@RequiredArgsConstructor
public class ClientHelpController {

    private final HelpDocumentMapper helpDocumentMapper;

    @GetMapping("/list")
    public R<List<HelpDocument>> list() {
        return R.ok(helpDocumentMapper.selectList(new LambdaQueryWrapper<HelpDocument>()
                .eq(HelpDocument::getStatus, 1)
                .orderByAsc(HelpDocument::getSortOrder)
                .orderByDesc(HelpDocument::getId)));
    }
}
