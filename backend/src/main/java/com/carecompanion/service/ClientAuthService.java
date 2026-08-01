package com.carecompanion.service;

import cn.hutool.core.lang.Validator;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.entity.BizUser;
import com.carecompanion.mapper.BizUserMapper;
import com.carecompanion.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class ClientAuthService {
    private final BizUserMapper userMapper;
    private final PasswordEncoder encoder;
    private final JwtUtil jwtUtil;
    private final VerificationMailSender verificationMailSender;

    /**
     * 登录/重置密码：手机号 -> 验证码
     */
    private final Map<String, String> loginCodeByPhone = new ConcurrentHashMap<>();
    /**
     * 验证码登录：邮箱(小写) -> 验证码  ConcurrentHashMap线程安全
     */
    private final Map<String, String> loginCodeByEmail = new ConcurrentHashMap<>();
    /**
     * 注册：邮箱(小写) -> 验证码
     */
    private final Map<String, String> registerEmailCode = new ConcurrentHashMap<>();

    /**
     * 联调固定验证码；优先 mail.fixed-code，兼容旧配置 sms.fixed-code
     */
    @Value("${carecompanion.mail.fixed-code:${carecompanion.sms.fixed-code:}}")
    private String fixedLoginCode;

    //    全小写统一格式化邮箱
    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    //生成 6 位数字验证码
    private String newVerifyCode() {
        return (fixedLoginCode != null && !fixedLoginCode.isEmpty())
                ? fixedLoginCode.trim()
                : String.format("%06d", ThreadLocalRandom.current().nextInt(1_000_000));
    }

    /**
     * 注册前发送邮箱验证码
     */
    public void sendRegisterCode(String emailRaw) {
        String email = normalizeEmail(emailRaw);
        if (email == null || email.isEmpty() || !Validator.isEmail(email)) {
            throw new BusinessException("邮箱格式不正确");
        }
        if (userMapper.selectCount(new LambdaQueryWrapper<BizUser>().eq(BizUser::getEmail, email)) > 0) {
            throw new BusinessException("该邮箱已注册");
        }
        String code = newVerifyCode();
//        Map<String, String> loginCodeByEmail
        registerEmailCode.put(email, code);
//        发送邮箱
        verificationMailSender.sendVerificationCode(email, code, "用户注册验证");
    }

    /**
     * 用户注册
     *
     * @param phone
     * @param password
     * @param nickname
     * @param emailRaw
     * @param registerCode
     * @return
     */
    public Map<String, Object> register(String phone, String password, String nickname, String emailRaw, String registerCode) {
        String email = normalizeEmail(emailRaw);
        if (email == null || email.isEmpty() || !Validator.isEmail(email)) {
            throw new BusinessException("邮箱格式不正确");
        }
        verifyRegisterEmailCode(email, registerCode);
        if (userMapper.selectCount(new LambdaQueryWrapper<BizUser>().eq(BizUser::getPhone, phone)) > 0) {
            throw new BusinessException("手机号已注册");
        }
        if (userMapper.selectCount(new LambdaQueryWrapper<BizUser>().eq(BizUser::getEmail, email)) > 0) {
            throw new BusinessException("该邮箱已注册");
        }
        BizUser u = new BizUser();
        u.setPhone(phone);
        u.setEmail(email);
        u.setPassword(encoder.encode(password));
        u.setNickname(nickname == null || nickname.isEmpty() ? "用户" + phone.substring(7) : nickname);
        u.setStatus(1);
        userMapper.insert(u);

        return tokenOf(u);
    }

    public Map<String, Object> login(String phone, String password) {
        BizUser u = userMapper.selectOne(new LambdaQueryWrapper<BizUser>().eq(BizUser::getPhone, phone));
        if (u == null || !encoder.matches(password, u.getPassword())) {
            throw new BusinessException("账号或密码错误");
        }
        if (u.getStatus() != 1) throw new BusinessException("账号已禁用");
//        生成token
        return tokenOf(u);
    }

    public Map<String, Object> loginByCode(String phone, String code) {
        verifyPhoneCode(phone, code);
        BizUser u = userMapper.selectOne(new LambdaQueryWrapper<BizUser>().eq(BizUser::getPhone, phone));
        if (u == null) throw new BusinessException("请先注册");
        if (u.getStatus() != 1) throw new BusinessException("账号已禁用");
        loginCodeByPhone.remove(phone);
        return tokenOf(u);
    }

    public Map<String, Object> loginByEmailCode(String emailRaw, String code) {
        String email = normalizeEmail(emailRaw);
        if (email == null || email.isBlank()) {
            throw new BusinessException("邮箱不能为空");
        }
        verifyEmailCode(email, code);
        BizUser u = userMapper.selectOne(new LambdaQueryWrapper<BizUser>().eq(BizUser::getEmail, email));
        if (u == null) throw new BusinessException("请先注册");
        if (u.getStatus() != 1) throw new BusinessException("账号已禁用");
        loginCodeByEmail.remove(email);
        return tokenOf(u);
    }

    public void sendLoginCode(String phone) {
        BizUser u = userMapper.selectOne(new LambdaQueryWrapper<BizUser>().eq(BizUser::getPhone, phone));
        if (u == null) {
            throw new BusinessException("手机号未注册");
        }
        if (u.getEmail() == null || u.getEmail().isBlank()) {
            throw new BusinessException("该账号未绑定邮箱，请使用密码登录或联系客服");
        }
        String code = newVerifyCode();
        loginCodeByPhone.put(phone, code);
        verificationMailSender.sendVerificationCode(u.getEmail().trim(), code, "用户登录验证");
    }

    /**
     * 登录邮箱验证
     *
     * @param emailRaw
     */
    public void sendLoginCodeByEmail(String emailRaw) {
//        全小写统一格式化邮箱
        String email = normalizeEmail(emailRaw);
        if (email == null || email.isEmpty() || !Validator.isEmail(email)) {
            throw new BusinessException("邮箱格式不正确");
        }
        BizUser u = userMapper.selectOne(new LambdaQueryWrapper<BizUser>().eq(BizUser::getEmail, email));
        if (u == null) {
            throw new BusinessException("邮箱未注册");
        }
        //生成验证码  123456
        String code = newVerifyCode();

        loginCodeByEmail.put(email, code);
        verificationMailSender.sendVerificationCode(email, code, "用户登录验证");
    }

    public void resetPassword(String email, String code, String newPassword) {
        String emailRaw = email;
//        全小写统一格式化邮箱
        String normalizedEmail = normalizeEmail(emailRaw);
        if (normalizedEmail == null || normalizedEmail.isEmpty() || !Validator.isEmail(normalizedEmail)) {
            throw new BusinessException("邮箱格式不正确");
        }
        BizUser u = userMapper.selectOne(new LambdaQueryWrapper<BizUser>().eq(BizUser::getEmail, normalizedEmail));
        if (u == null) throw new BusinessException("邮箱未注册");

        String expectCode = loginCodeByEmail.get(normalizedEmail);//线程安全

        if (expectCode == null || !expectCode.equals(code)) {
            throw new BusinessException("验证码错误或已失效，请重新获取");
        }


        u.setPassword(encoder.encode(newPassword));
        userMapper.updateById(u);
        loginCodeByEmail.remove(normalizedEmail);
    }

    /**
     * 生成token
     *
     * @param u
     * @return
     */
    private Map<String, Object> tokenOf(BizUser u) {
        String token = jwtUtil.createToken("USER", u.getId());
        Map<String, Object> m = new HashMap<>();
        m.put("token", token);
        m.put("userId", u.getId());
        m.put("nickname", u.getNickname());
        m.put("phone", u.getPhone());
        m.put("email", u.getEmail());
        return m;
    }

    private void verifyRegisterEmailCode(String email, String code) {
        String expect = registerEmailCode.get(email);
        if (expect == null || !expect.equals(code)) {
            throw new BusinessException("邮箱验证码错误或已失效，请重新获取");
        }
        registerEmailCode.remove(email);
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
