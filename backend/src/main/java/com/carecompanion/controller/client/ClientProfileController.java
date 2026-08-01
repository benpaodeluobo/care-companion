package com.carecompanion.controller.client;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.common.api.R;
import com.carecompanion.common.constants.OrderStatus;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.BizUser;
import com.carecompanion.entity.Coupon;
import com.carecompanion.entity.UserCoupon;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.BizUserMapper;
import com.carecompanion.mapper.CouponMapper;
import com.carecompanion.mapper.UserCouponMapper;
import com.carecompanion.service.FileUploadService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 个人资料
 */
@RestController
@RequestMapping("/client/profile")
@RequiredArgsConstructor
public class ClientProfileController {

    private final BizUserMapper userMapper;
    private final PasswordEncoder encoder;
    private final FileUploadService fileUploadService;
    private final UserCouponMapper userCouponMapper;
    private final CouponMapper couponMapper;
    private final BizOrderMapper orderMapper;

    @GetMapping
    public R<BizUser> me(Authentication auth) {
        BizUser u = userMapper.selectById((Long) auth.getPrincipal());
        if (u != null)
            u.setPassword(null);
        return R.ok(u);
    }

    /**
     * 首页/我的：未用券数量、待支付订单数（用于角标与引导）
     * 
     * @param auth
     * @return
     */
    @GetMapping("/brief")
    public R<Map<String, Object>> brief(Authentication auth) {
        // 从认证中获取用户ID
        Long uid = (Long) auth.getPrincipal();
        LocalDateTime now = LocalDateTime.now();
        // 查询用户未用券
        List<UserCoupon> userCoupons = userCouponMapper.selectList(
                new LambdaQueryWrapper<UserCoupon>().eq(UserCoupon::getUserId, uid).eq(UserCoupon::getStatus, 0));// 未用券
        // 统计可用优惠券数量
        long usableCoupons = 0;
        for (UserCoupon uc : userCoupons) {
            Coupon c = couponMapper.selectById(uc.getCouponId());
            // 检查优惠券状态是否可用
            if (c != null && c.getStatus() != null && c.getStatus() == 1 && c.getEndTime() != null
                    && !c.getEndTime().isBefore(now)) {
                usableCoupons++;
            }
        }
        // 统计待支付订单数
        long pendingPay = orderMapper.selectCount(
                new LambdaQueryWrapper<BizOrder>()
                        .eq(BizOrder::getUserId, uid)
                        .eq(BizOrder::getStatus, OrderStatus.WAIT_PAY.getCode()));
        Map<String, Object> m = new HashMap<>();
        m.put("unusedCouponCount", usableCoupons);// 未用券数量
        m.put("pendingPayOrderCount", pendingPay);// 待支付订单数
        return R.ok(m);
    }

    @PutMapping
    public R<?> update(Authentication auth, @RequestBody BizUser body) {
        BizUser u = userMapper.selectById((Long) auth.getPrincipal());
        if (body.getNickname() != null)
            u.setNickname(body.getNickname());
        if (body.getPhone() != null) {
            String phone = body.getPhone().trim();
            if (!phone.isEmpty()) {
                Long cnt = userMapper.selectCount(new LambdaQueryWrapper<BizUser>()
                        .eq(BizUser::getPhone, phone).ne(BizUser::getId, u.getId()));
                if (cnt != null && cnt > 0) {
                    return R.fail("该手机号已被其他账号使用");
                }
            }
            u.setPhone(phone);
        }
        if (body.getEmail() != null) {
            String email = body.getEmail().trim();
            if (!email.isEmpty()) {
                Long cnt = userMapper.selectCount(new LambdaQueryWrapper<BizUser>()
                        .eq(BizUser::getEmail, email).ne(BizUser::getId, u.getId()));
                if (cnt != null && cnt > 0) {
                    return R.fail("该邮箱已被其他账号使用");
                }
            }
            u.setEmail(email);
        }
        userMapper.updateById(u);
        return R.ok();
    }

    @PostMapping("/avatar")
    public R<String> avatar(Authentication auth, @RequestParam("file") MultipartFile file) throws Exception {
        BizUser u = userMapper.selectById((Long) auth.getPrincipal());
        String path = fileUploadService.store(file, "user-avatar");
        u.setAvatar(path);
        userMapper.updateById(u);
        return R.ok(path);
    }

    @PostMapping("/password")
    public R<?> pwd(Authentication auth, @RequestBody PwdBody b) {
        BizUser u = userMapper.selectById((Long) auth.getPrincipal());
        if (!encoder.matches(b.getOldPassword(), u.getPassword()))
            return R.fail("原密码错误");
        u.setPassword(encoder.encode(b.getNewPassword()));
        userMapper.updateById(u);
        return R.ok();
    }

    @Data
    public static class PwdBody {
        private String oldPassword;
        private String newPassword;
    }
}
