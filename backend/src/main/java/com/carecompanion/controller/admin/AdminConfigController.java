package com.carecompanion.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.BizProvider;
import com.carecompanion.entity.SystemConfig;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.mapper.SystemConfigMapper;
import com.carecompanion.service.ProviderLevelService;
import com.carecompanion.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/admin/config")
@RequiredArgsConstructor
public class AdminConfigController {
    private final SystemConfigMapper mapper;
    private final SystemConfigService configService;
    private final ProviderLevelService providerLevelService;
    private final BizProviderMapper providerMapper;

    @GetMapping("/list")
    public R<Page<SystemConfig>> list(@RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") int size) {
        return R.ok(mapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<>()));
    }

    @PostMapping
    public R<?> save(@RequestBody SystemConfig c) {
        configService.save(c.getConfigKey(), c.getConfigValue());
        if (c.getConfigKey() != null && c.getConfigKey().startsWith("provider_level_")) {
            List<BizProvider> providers = providerMapper.selectList(new LambdaQueryWrapper<>());
            for (BizProvider p : providers) {
                providerLevelService.recalculateLevel(p.getId());
            }
        }
        return R.ok();
    }
}
