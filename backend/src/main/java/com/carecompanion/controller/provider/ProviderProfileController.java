package com.carecompanion.controller.provider;

import com.carecompanion.common.api.R;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.entity.BizProvider;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.service.FileUploadService;
import com.carecompanion.service.ProviderAutoGrabRedisService;
import com.carecompanion.service.ProviderLevelService;
import com.carecompanion.service.SystemConfigService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 陪诊端个人 信息
 */
@RestController
@RequestMapping("/provider/profile")
@RequiredArgsConstructor
public class ProviderProfileController {
    private final BizProviderMapper mapper;
    private final PasswordEncoder encoder;
    private final FileUploadService fileUploadService;
    private final ProviderAutoGrabRedisService autoGrabService;
    private final SystemConfigService configService;
    private final ProviderLevelService providerLevelService;

    /**
     * 获取陪诊师个人信息
     *
     * @param auth
     * @return
     */
    @GetMapping
    public R<Map<String, Object>> me(Authentication auth) {
        Long providerId = (Long) auth.getPrincipal();
        // 1、重新计算陪诊师等级
        providerLevelService.recalculateLevel(providerId);
        // 2、查询陪诊师信息
        BizProvider p = mapper.selectById(providerId);
        if (p != null) p.setPassword(null);
        // 3、返回陪诊师信息
        Map<String, Object> result = new java.util.HashMap<>();
        result.put("id", p.getId());
        result.put("phone", p.getPhone());
        result.put("email", p.getEmail());
        result.put("realName", p.getRealName());
        result.put("avatar", p.getAvatar());
        result.put("certStatus", p.getCertStatus());
        result.put("level", p.getLevel());
        result.put("autoGrab", autoGrabService.isAutoGrabEnabled(providerId));//是否自动接单
        // 4、佣金比例     如果没查到那就默认0.75
        result.put("commissionRate", configService.getDecimal("provider_commission_rate", new java.math.BigDecimal("0.75")));
        return R.ok(result);
    }

    /**
     * 切换自动接单
     *
     * @param auth
     * @param body
     * @return
     */
    @PostMapping("/auto-grab")
    public R<?> updateAutoGrab(Authentication auth, @RequestBody Map<String, Boolean> body) {
        Long providerId = (Long) auth.getPrincipal();

        autoGrabService.setAutoGrab(providerId, body.getOrDefault("enabled", true));
        return R.ok();
    }

    @PostMapping("/cert")
    public R<?> cert(Authentication auth, @RequestBody CertBody b) {
        BizProvider p = mapper.selectById((Long) auth.getPrincipal());
        p.setIdCard(b.getIdCard() == null ? "" : b.getIdCard());
        p.setCertStatus(0);
        p.setCertRemark("待审核");
        mapper.updateById(p);
        return R.ok();
    }

    @PostMapping("/cert-photo")
    public R<String> certPhoto(Authentication auth, @RequestParam("file") MultipartFile file) throws Exception {
        BizProvider p = mapper.selectById((Long) auth.getPrincipal());
        String path = fileUploadService.store(file, "provider-cert");
        p.setCertPhotoUrl(path);
        p.setCertStatus(0);
        p.setCertRemark("待审核");
        mapper.updateById(p);
        return R.ok(path);
    }

    @PostMapping("/avatar")
    public R<String> avatar(Authentication auth, @RequestParam("file") MultipartFile file) throws Exception {
        BizProvider p = mapper.selectById((Long) auth.getPrincipal());
        String path = fileUploadService.store(file, "provider-avatar");
        p.setAvatar(path);
        mapper.updateById(p);
        return R.ok(path);
    }

    @PostMapping("/update")
    public R<?> update(Authentication auth, @RequestBody UpdateBody b) {
        BizProvider p = mapper.selectById((Long) auth.getPrincipal());
        if (b.getRealName() != null && !b.getRealName().isBlank()) {
            p.setRealName(b.getRealName().trim());
        }
        if (b.getPhone() != null) {
            String phone = b.getPhone().trim();
            if (!phone.isEmpty()) {
                Long cnt = mapper.selectCount(new LambdaQueryWrapper<BizProvider>()
                        .eq(BizProvider::getPhone, phone).ne(BizProvider::getId, p.getId()));
                if (cnt != null && cnt > 0) {
                    return R.fail("该手机号已被其他账号使用");
                }
            }
            p.setPhone(phone);
        }
        if (b.getEmail() != null) {
            String email = b.getEmail().trim();
            if (!email.isEmpty()) {
                Long cnt = mapper.selectCount(new LambdaQueryWrapper<BizProvider>()
                        .eq(BizProvider::getEmail, email).ne(BizProvider::getId, p.getId()));
                if (cnt != null && cnt > 0) {
                    return R.fail("该邮箱已被其他账号使用");
                }
            }
            p.setEmail(email);
        }
        mapper.updateById(p);
        return R.ok();
    }

    @PostMapping("/password")
    public R<?> pwd(Authentication auth, @RequestBody PwdBody b) {
        BizProvider p = mapper.selectById((Long) auth.getPrincipal());
        if (!encoder.matches(b.getOldPassword(), p.getPassword())) return R.fail("原密码错误");
        p.setPassword(encoder.encode(b.getNewPassword()));
        mapper.updateById(p);
        return R.ok();
    }

    @Data
    public static class CertBody {
        private String idCard;
    }

    @Data
    public static class PwdBody {
        private String oldPassword;
        private String newPassword;
    }

    @Data
    public static class UpdateBody {
        private String realName;
        private String phone;
        private String email;
    }
}