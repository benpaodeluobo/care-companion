package com.carecompanion.service;

import cn.hutool.core.lang.Validator;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.entity.BizProvider;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class ProviderAuthService {
    private final BizProviderMapper mapper;
    private final PasswordEncoder encoder;
    private final JwtUtil jwtUtil;
    private final VerificationMailSender verificationMailSender;

    private final Map<String, String> loginCodeByPhone = new ConcurrentHashMap<>();
    private final Map<String, String> loginCodeByEmail = new ConcurrentHashMap<>();
    private final Map<String, String> registerEmailCode = new ConcurrentHashMap<>();

    @Value("${carecompanion.mail.fixed-code:${carecompanion.sms.fixed-code:}}")
    private String fixedLoginCode;

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private String newVerifyCode() {
        return (fixedLoginCode != null && !fixedLoginCode.isEmpty())
                ? fixedLoginCode.trim()
                : String.format("%06d", ThreadLocalRandom.current().nextInt(1_000_000));
    }

    public void sendRegisterCode(String emailRaw) {
        String email = normalizeEmail(emailRaw);
        if (email == null || email.isEmpty() || !Validator.isEmail(email)) {
            throw new BusinessException("邮箱格式不正确");
        }
        if (mapper.selectCount(new LambdaQueryWrapper<BizProvider>().eq(BizProvider::getEmail, email)) > 0) {
            throw new BusinessException("该邮箱已注册");
        }
        String code = newVerifyCode();
        registerEmailCode.put(email, code);
        verificationMailSender.sendVerificationCode(email, code, "服务者注册验证");
    }

    public Map<String, Object> register(String phone, String password, String realName, String emailRaw, String registerCode) {
        String email = normalizeEmail(emailRaw);
        if (email == null || email.isEmpty() || !Validator.isEmail(email)) {
            throw new BusinessException("邮箱格式不正确");
        }
        verifyRegisterEmailCode(email, registerCode);
        if (mapper.selectCount(new LambdaQueryWrapper<BizProvider>().eq(BizProvider::getPhone, phone)) > 0) {
            throw new BusinessException("手机号已注册");
        }
        if (mapper.selectCount(new LambdaQueryWrapper<BizProvider>().eq(BizProvider::getEmail, email)) > 0) {
            throw new BusinessException("该邮箱已注册");
        }
        BizProvider p = new BizProvider();
        p.setPhone(phone);
        p.setEmail(email);
        p.setPassword(encoder.encode(password));
        p.setRealName(realName);
        p.setCertStatus(-1);
        p.setLevel(1);
        p.setStatus(1);
        p.setTotalEarning(BigDecimal.ZERO);
        mapper.insert(p);
        return tokenOf(p);
    }

//    陪诊师登录
    public Map<String, Object> login(String phone, String password) {
        BizProvider p = mapper.selectOne(new LambdaQueryWrapper<BizProvider>().eq(BizProvider::getPhone, phone));
        if (p == null || !encoder.matches(password, p.getPassword())) {
            throw new BusinessException("账号或密码错误");
        }
        if (p.getStatus() != 1) throw new BusinessException("账号已禁用");
        return tokenOf(p);// 生成JWT返回给客户端
    }

    public Map<String, Object> loginByCode(String phone, String code) {
        verifyPhoneCode(phone, code);
        BizProvider p = mapper.selectOne(new LambdaQueryWrapper<BizProvider>().eq(BizProvider::getPhone, phone));
        if (p == null) throw new BusinessException("请先注册");
        if (p.getStatus() != 1) throw new BusinessException("账号已禁用");
        loginCodeByPhone.remove(phone);
        return tokenOf(p);
    }

    public void sendLoginCode(String phone) {
        BizProvider p = mapper.selectOne(new LambdaQueryWrapper<BizProvider>().eq(BizProvider::getPhone, phone));
        if (p == null) {
            throw new BusinessException("手机号未注册");
        }
        if (p.getEmail() == null || p.getEmail().isBlank()) {
            throw new BusinessException("该账号未绑定邮箱，请使用密码登录或联系客服");
        }
        String code = newVerifyCode();
        loginCodeByPhone.put(phone, code);
        verificationMailSender.sendVerificationCode(p.getEmail().trim(), code, "服务者登录验证");
    }

    private Map<String, Object> tokenOf(BizProvider p) {
        Map<String, Object> m = new HashMap<>();
        m.put("token", jwtUtil.createToken("PROVIDER", p.getId()));
        m.put("providerId", p.getId());
        m.put("realName", p.getRealName());
        m.put("certStatus", p.getCertStatus());
        m.put("email", p.getEmail());
        return m;
    }

    private void verifyRegisterEmailCode(String email, String code) {
        String expect = registerEmailCode.get(email);
        if (expect == null || !expect.equals(code)) {
            throw new BusinessException("邮箱验证码错误或已失效，请重新获取");
        }
        registerEmailCode.remove(email);
    }

    public Map<String, Object> loginByEmailCode(String emailRaw, String code) {
        String email = normalizeEmail(emailRaw);
        if (email == null || email.isBlank()) {
            throw new BusinessException("邮箱不能为空");
        }
        verifyEmailCode(email, code);
        BizProvider p = mapper.selectOne(new LambdaQueryWrapper<BizProvider>().eq(BizProvider::getEmail, email));
        if (p == null) throw new BusinessException("请先注册");
        if (p.getStatus() != 1) throw new BusinessException("账号已禁用");
        loginCodeByEmail.remove(email);
        return tokenOf(p);
    }

    public void sendLoginCodeByEmail(String emailRaw) {
        String email = normalizeEmail(emailRaw);
        if (email == null || email.isEmpty() || !Validator.isEmail(email)) {
            throw new BusinessException("邮箱格式不正确");
        }
        BizProvider p = mapper.selectOne(new LambdaQueryWrapper<BizProvider>().eq(BizProvider::getEmail, email));
        if (p == null) {
            throw new BusinessException("邮箱未注册");
        }
        String code = newVerifyCode();
        loginCodeByEmail.put(email, code);
        verificationMailSender.sendVerificationCode(email, code, "服务者登录验证");
    }

    public void resetPassword(String emailRaw, String code, String newPassword) {
        String email = normalizeEmail(emailRaw);
        if (email == null || email.isEmpty() || !Validator.isEmail(email)) {
            throw new BusinessException("邮箱格式不正确");
        }
        BizProvider p = mapper.selectOne(new LambdaQueryWrapper<BizProvider>().eq(BizProvider::getEmail, email));
        if (p == null) throw new BusinessException("邮箱未注册");
        String expectCode = loginCodeByEmail.get(email);
        if (expectCode == null || !expectCode.equals(code)) {
            throw new BusinessException("验证码错误或已失效，请重新获取");
        }
        p.setPassword(encoder.encode(newPassword));
        mapper.updateById(p);
        loginCodeByEmail.remove(email);
    }

    private void verifyPhoneCode(String phone, String code) {
        String expect = loginCodeByPhone.get(phone);
        if (expect == null || !expect.equals(code)) {
            throw new BusinessException("验证码错误或已失效，请重新获取");
        }
    }

    private void verifyEmailCode(String email, String code) {
        String expect = loginCodeByEmail.get(email);
        if (expect == null || !expect.equals(code)) {
            throw new BusinessException("验证码错误或已失效，请重新获取");
        }
    }
}
