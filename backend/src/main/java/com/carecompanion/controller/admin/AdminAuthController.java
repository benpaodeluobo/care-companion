package com.carecompanion.controller.admin;

import com.carecompanion.common.api.R;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.service.AdminAuthService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 管理端：登录、获取当前登录者信息、修改当前登录者信息、修改当前登录者密码、上传当前登录者头像
 */
@RestController
@RequestMapping("/admin/auth")
@RequiredArgsConstructor
public class AdminAuthController {
    private final AdminAuthService authService;

    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestBody LoginBody b) {
        return R.ok(authService.login(b.getUsername(), b.getPassword()));
    }

    /**
     * 获取登陆者信息和权限
     * @return
     */
    @GetMapping("/profile")
    public R<Map<String, Object>> profile() {
        // 1. Spring Security获取当前登录用户的认证信息
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Long)) {
            throw new BusinessException("未登录");
        }
        //        getPrincipal() 获取当前登录者ID
        return R.ok(authService.profile((Long) auth.getPrincipal()));
    }

    /** 当前登录管理员头像（写入 OSS/本地存储后更新 sys_admin.avatar） */
    @PostMapping("/avatar")
    public R<String> avatar(Authentication auth, @RequestParam("file") MultipartFile file) throws Exception {
        if (auth == null || !(auth.getPrincipal() instanceof Long)) {
            throw new BusinessException("未登录");
        }

        return R.ok(authService.updateAvatar((Long) auth.getPrincipal(), file));
    }

    @Data
    public static class LoginBody {
        private String username;
        private String password;
    }
}
