package com.carecompanion.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.dto.ProviderPerformanceRow;
import com.carecompanion.entity.BizProvider;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.service.FileUploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * 陪诊师管理
 */
@RestController
@RequestMapping("/admin/provider")
@RequiredArgsConstructor
public class AdminProviderManageController {
    private final BizProviderMapper mapper;
    private final PasswordEncoder encoder;
    private final FileUploadService fileUploadService;

    @PostMapping("/upload-avatar")
    public R<String> uploadAvatar(@RequestParam("file") MultipartFile file) throws IOException {
        return R.ok(fileUploadService.store(file, "provider-avatar"));
    }

    @PostMapping("/upload-cert")
    public R<String> uploadCert(@RequestParam("file") MultipartFile file) throws IOException {
        return R.ok(fileUploadService.store(file, "provider-cert"));
    }

    @GetMapping("/page")
    public R<?> page(@RequestParam(required = false) String phone,
                     @RequestParam(required = false) String realName,
                     @RequestParam(required = false) Integer certStatus,
                     @RequestParam(required = false) Integer status,
                     @RequestParam(defaultValue = "1") int page,
                     @RequestParam(defaultValue = "9") int size) {
        LambdaQueryWrapper<BizProvider> q = new LambdaQueryWrapper<BizProvider>().orderByDesc(BizProvider::getCreateTime);
        if (phone != null && !phone.isEmpty()) q.like(BizProvider::getPhone, phone);
        if (realName != null && !realName.isEmpty()) q.like(BizProvider::getRealName, realName);
        if (certStatus != null) q.eq(BizProvider::getCertStatus, certStatus);
        if (status != null) q.eq(BizProvider::getStatus, status);
        Page<BizProvider> p = mapper.selectPage(new Page<>(page, size), q);
        p.getRecords().forEach(x -> x.setPassword(null));
        return R.ok(p);
    }

//    <!--陪诊师ID、真名、手机号、等级、服务订单数量、平均评价、评价数量、总收益-->
    @GetMapping("/performance/page")
    public R<?> performancePage(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size) {
        return R.ok(mapper.selectPerformancePage(new Page<>(page, size)));
    }

    @PostMapping("/cert/{id}")
    public R<?> cert(@PathVariable Long id, @RequestParam int status, @RequestParam(required = false) String remark) {
        BizProvider p = mapper.selectById(id);
        p.setCertStatus(status);
        p.setCertRemark(remark == null ? "" : remark);
        mapper.updateById(p);
        return R.ok();
    }

    /**
     * 保存陪诊师数据
     * @param p
     * @return
     */
    @PostMapping
    public R<?> save(@RequestBody BizProvider p) {
        if (p.getId() == null) {
            if (p.getEmail() == null || p.getEmail().isBlank()) {
                return R.fail("邮箱不能为空");
            }
            if (mapper.selectCount(new LambdaQueryWrapper<BizProvider>()
                    .eq(BizProvider::getEmail, p.getEmail().trim())) > 0) {
                return R.fail("邮箱已存在");
            }
            p.setEmail(p.getEmail().trim());
            p.setPassword(encoder.encode(p.getPassword() != null ? p.getPassword() : "123456"));
//            累计收益
            if (p.getTotalEarning() == null) p.setTotalEarning(java.math.BigDecimal.ZERO);

            if (p.getAvatar() != null) {
                p.setAvatar(p.getAvatar().trim());
            }
//            认证照片
            if (p.getCertPhotoUrl() != null) {
                p.setCertPhotoUrl(p.getCertPhotoUrl().trim());
            }
            mapper.insert(p);
        } else {
//            之前的数据old
            BizProvider old = mapper.selectById(p.getId());
            if (p.getPassword() != null && !p.getPassword().isEmpty()) {
                old.setPassword(encoder.encode(p.getPassword()));
            }
            old.setRealName(p.getRealName());
            if (p.getAvatar() != null) {
                old.setAvatar(p.getAvatar().trim());
            }
            old.setIdCard(p.getIdCard() != null ? p.getIdCard() : old.getIdCard());
            old.setCertPhotoUrl(p.getCertPhotoUrl() != null ? p.getCertPhotoUrl() : old.getCertPhotoUrl());
            old.setStatus(p.getStatus());
            old.setCertStatus(p.getCertStatus());
            if (p.getEmail() != null && !p.getEmail().isBlank()) {
                String ne = p.getEmail().trim();
                Long cnt = mapper.selectCount(new LambdaQueryWrapper<BizProvider>()
                        .eq(BizProvider::getEmail, ne).ne(BizProvider::getId, old.getId()));
                if (cnt != null && cnt > 0) {
                    return R.fail("邮箱已被其他账号使用");
                }
                old.setEmail(ne);
            }
            mapper.updateById(old);
        }
        return R.ok();
    }

    @DeleteMapping("/{id}")
    public R<?> del(@PathVariable Long id) {
        mapper.deleteById(id);
        return R.ok();
    }
}
