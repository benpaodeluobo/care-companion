package com.carecompanion.controller.provider;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.BizProvider;
import com.carecompanion.entity.ProviderEarning;
import com.carecompanion.entity.ProviderWithdrawal;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.mapper.ProviderEarningMapper;
import com.carecompanion.mapper.ProviderWithdrawalMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

/**
 * 陪诊端金融管理
 */
@RestController
@RequestMapping("/provider/finance")
@RequiredArgsConstructor
public class ProviderFinanceController {

    private final ProviderEarningMapper earningMapper;
    private final ProviderWithdrawalMapper withdrawalMapper;
    private final BizProviderMapper providerMapper;

    private Long pid(Authentication a) {
        return (Long) a.getPrincipal();
    }

    @GetMapping("/earnings")
    public R<?> earnings(Authentication auth,
                         @RequestParam(defaultValue = "1") int page,
                         @RequestParam(defaultValue = "20") int size) {
        return R.ok(earningMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<ProviderEarning>()
                        .eq(ProviderEarning::getProviderId, pid(auth))
                        .orderByDesc(ProviderEarning::getCreateTime)));
    }

    @GetMapping("/withdrawals")
    public R<?> withdrawals(Authentication auth,
                            @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "20") int size) {
        return R.ok(withdrawalMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<ProviderWithdrawal>()
                        .eq(ProviderWithdrawal::getProviderId, pid(auth))
                        .orderByDesc(ProviderWithdrawal::getCreateTime)));
    }

    @GetMapping("/balance")
    public R<?> balance(Authentication auth) {
        Long p = pid(auth);
        BizProvider provider = providerMapper.selectById(p);
        BigDecimal totalEarn = provider != null && provider.getTotalEarning() != null
                ? provider.getTotalEarning() : BigDecimal.ZERO;
        BigDecimal withdrawn = withdrawalMapper.selectList(
                new LambdaQueryWrapper<ProviderWithdrawal>().eq(ProviderWithdrawal::getProviderId, p)
                        .in(ProviderWithdrawal::getStatus, 0, 1, 3))
                .stream().map(ProviderWithdrawal::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal bal = totalEarn.subtract(withdrawn);
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        result.put("totalEarning", totalEarn);
        result.put("withdrawn", withdrawn);
        result.put("balance", bal.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : bal);
        return R.ok(result);
    }

    @PostMapping("/withdraw")
    public R<?> withdraw(Authentication auth, @RequestBody WBody b) {
        Long p = pid(auth);
        BizProvider provider = providerMapper.selectById(p);
        BigDecimal totalEarn = provider != null && provider.getTotalEarning() != null
                ? provider.getTotalEarning() : BigDecimal.ZERO;
        BigDecimal withdrawn = withdrawalMapper.selectList(
                new LambdaQueryWrapper<ProviderWithdrawal>().eq(ProviderWithdrawal::getProviderId, p)
                        .in(ProviderWithdrawal::getStatus, 0, 1, 3))
                .stream().map(ProviderWithdrawal::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal bal = totalEarn.subtract(withdrawn);
        if (b.getAmount().compareTo(BigDecimal.TEN) < 0) return R.fail("最低提现10元");
        if (b.getAmount().compareTo(bal) > 0) return R.fail("可提现余额不足");
        ProviderWithdrawal w = new ProviderWithdrawal();
        w.setProviderId(p);
        w.setAmount(b.getAmount());
        w.setAccountName(b.getAccountName());
        w.setAccountNo(b.getAccountNo());
        w.setStatus(0);
        withdrawalMapper.insert(w);
        return R.ok();
    }

    @Data
    public static class WBody {
        private BigDecimal amount;
        private String accountName;
        private String accountNo;
    }
}
