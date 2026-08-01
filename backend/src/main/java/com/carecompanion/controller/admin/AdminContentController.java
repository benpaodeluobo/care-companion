package com.carecompanion.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.Announcement;
import com.carecompanion.entity.Faq;
import com.carecompanion.entity.HelpDocument;
import com.carecompanion.mapper.AnnouncementMapper;
import com.carecompanion.mapper.FaqMapper;
import com.carecompanion.mapper.HelpDocumentMapper;
import com.carecompanion.service.HomeCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端：公告、常见问题、帮助文档
 */
@RestController
@RequestMapping("/admin/content")
@RequiredArgsConstructor
public class AdminContentController {
    private final AnnouncementMapper annMapper;
    private final FaqMapper faqMapper;
    private final HelpDocumentMapper helpDocumentMapper;
    private final HomeCacheService homeCacheService;

    @GetMapping("/announcement/page")
    public R<?> annPage(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "14") int size) {
        return R.ok(annMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<Announcement>().orderByDesc(Announcement::getCreateTime)));
    }

    @PostMapping("/announcement")
    public R<?> annSave(@RequestBody Announcement a) {
        if (a.getId() == null) annMapper.insert(a);
        else annMapper.updateById(a);
        homeCacheService.evictHome();
        return R.ok();
    }

    @DeleteMapping("/announcement/{id}")
    public R<?> annDel(@PathVariable Long id) {
        annMapper.deleteById(id);
        homeCacheService.evictHome();
        return R.ok();
    }

    @GetMapping("/faq/page")
    public R<?> faqPage(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size) {
        return R.ok(faqMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<Faq>().orderByAsc(Faq::getSortOrder)));
    }

    @PostMapping("/faq")
    public R<?> faqSave(@RequestBody Faq f) {
        if (f.getId() == null) faqMapper.insert(f);
        else faqMapper.updateById(f);
        return R.ok();
    }

    @DeleteMapping("/faq/{id}")
    public R<?> faqDel(@PathVariable Long id) {
        faqMapper.deleteById(id);
        return R.ok();
    }

    @GetMapping("/help/page")
    public R<?> helpPage(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "14") int size) {
        return R.ok(helpDocumentMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<HelpDocument>().orderByAsc(HelpDocument::getSortOrder).orderByDesc(HelpDocument::getId)));
    }

    @PostMapping("/help")
    public R<?> helpSave(@RequestBody HelpDocument h) {
        if (h.getId() == null) {
            if (h.getStatus() == null) {
                h.setStatus(1);
            }
            helpDocumentMapper.insert(h);
        } else {
            helpDocumentMapper.updateById(h);
        }
        return R.ok();
    }

    @DeleteMapping("/help/{id}")
    public R<?> helpDel(@PathVariable Long id) {
        helpDocumentMapper.deleteById(id);
        return R.ok();
    }
}
