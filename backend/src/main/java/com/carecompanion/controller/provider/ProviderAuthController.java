package com.carecompanion.controller.provider;

import com.carecompanion.common.api.R;
import com.carecompanion.service.ProviderAuthService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotBlank;
import java.util.Map;

/**
 * 陪诊师注册认证
 */
@RestController
@RequestMapping("/provider/auth")
@RequiredArgsConstructor
public class ProviderAuthController {
    private final ProviderAuthService authService;

    @PostMapping("/sendRegisterCode")
    public R<?> sendRegisterCode(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        if (email == null || email.isBlank()) {
            return R.fail("请填写邮箱");
        }
        authService.sendRegisterCode(email);
        return R.ok(Map.of("hint", "验证码已发送，请查看邮箱（若未收到可稍候或检查垃圾箱）"));
    }

    @PostMapping("/register")
    public R<Map<String, Object>> register(@RequestBody RegBody b) {
        return R.ok(authService.register(b.getPhone(), b.getPassword(), b.getRealName(), b.getEmail(), b.getCode()));
    }

    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestBody LoginBody b) {
        return R.ok(authService.login(b.getPhone(), b.getPassword()));
    }

    @PostMapping("/loginCode")
    public R<Map<String, Object>> loginCode(@RequestBody CodeBody b) {
        String email = b.getEmail();
        String phone = b.getPhone();
        if ((email == null || email.isBlank()) && phone != null && phone.contains("@")) {
            email = phone;
        }
        if (email != null && !email.isBlank()) {
            return R.ok(authService.loginByEmailCode(email, b.getCode()));
        }
        if (phone != null && !phone.isBlank()) {
            return R.ok(authService.loginByCode(phone, b.getCode()));
        }
        return R.fail("请提供手机号或邮箱");
    }

    @PostMapping("/sendCode")
    public R<?> sendCode(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        String phone = body.get("phone");
        if ((email == null || email.isBlank()) && body.get("account") != null && body.get("account").contains("@")) {
            email = body.get("account");
        }
        if ((email == null || email.isBlank()) && phone != null && phone.contains("@")) {
            email = phone;
        }
        if (email != null && !email.isBlank()) {
            authService.sendLoginCodeByEmail(email);
            return R.ok(Map.of("hint", "验证码已发送，请查看邮箱（若未收到可稍候或检查垃圾箱）"));
        }
        if (phone == null || phone.length() < 11) return R.fail("请填写登录邮箱或手机号");
        authService.sendLoginCode(phone);
        return R.ok(Map.of("hint", "验证码已发送至该账号绑定邮箱，请查收"));
    }

    @PostMapping("/resetPassword")
    public R<?> resetPassword(@RequestBody ResetBody b) {
        authService.resetPassword(b.getEmail(), b.getCode(), b.getNewPassword());
        return R.ok();
    }

    @Data
    public static class RegBody {
        @NotBlank private String phone;
        @NotBlank private String email;
        @NotBlank private String code;
        @NotBlank private String password;
        @NotBlank private String realName;
    }

    @Data
    public static class LoginBody {
        @NotBlank private String phone;
        @NotBlank private String password;
    }

    @Data
    public static class CodeBody {
        private String phone;
        private String email;
        @NotBlank private String code;
    }

    @Data
    public static class ResetBody {
        @NotBlank private String email;
        @NotBlank private String code;
        @NotBlank private String newPassword;
    }
}
