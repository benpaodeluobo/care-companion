package com.carecompanion.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.entity.Coupon;
import com.carecompanion.entity.ServiceType;
import com.carecompanion.entity.ServiceTypeItem;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.mapper.CouponMapper;
import com.carecompanion.mapper.ServiceTypeItemMapper;
import com.carecompanion.mapper.ServiceTypeMapper;
import com.carecompanion.service.CouponStockRedisService;
import com.carecompanion.service.HomeCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final BizProviderMapper providerMapper;
    private final CouponMapper couponMapper;
    private final ServiceTypeMapper serviceTypeMapper;
    private final ServiceTypeItemMapper serviceTypeItemMapper;
    private final PasswordEncoder passwordEncoder;
    private final CouponStockRedisService couponStockRedis;
    private final HomeCacheService homeCacheService;
    private final DataSource dataSource;

    @Override
    public void run(String... args) {
        initServiceTypeItems();
        initCouponNewUserOnly();
        couponStockRedis.syncStocks();
        warmUpHomeCache();
    }

    private void warmUpHomeCache() {
        try {
            log.info("Starting home cache warmup...");
            homeCacheService.getHomeData();
            log.info("Home cache warmup completed");
        } catch (Exception e) {
            log.warn("Home cache warmup failed: {}", e.getMessage());
        }
    }

    private void initServiceTypeItems() {
        if (serviceTypeItemMapper.selectCount(new LambdaQueryWrapper<>()) > 0) return;
        List<ServiceType> types = serviceTypeMapper.selectList(new LambdaQueryWrapper<>());
        Map<String, Long> nameToId = new java.util.HashMap<>();
        for (ServiceType t : types) nameToId.put(t.getName(), t.getId());

        insertItem(nameToId.get("全程陪诊"), "加急当日排期", new BigDecimal("50.00"), 1);
        insertItem(nameToId.get("全程陪诊"), "轮椅推送协助", new BigDecimal("30.00"), 2);
        insertItem(nameToId.get("全程陪诊"), "VIP绿色通道", new BigDecimal("80.00"), 3);

        insertItem(nameToId.get("代办跑腿"), "加急代办", new BigDecimal("20.00"), 1);
        insertItem(nameToId.get("代办跑腿"), "跨院区跑腿", new BigDecimal("15.00"), 2);

        insertItem(nameToId.get("诊前咨询"), "专家号预约指导", new BigDecimal("25.00"), 1);
        insertItem(nameToId.get("诊前咨询"), "检查注意事项解读", new BigDecimal("10.00"), 2);
    }

    private void insertItem(Long typeId, String name, BigDecimal price, int sort) {
        if (typeId == null) return;
        ServiceTypeItem item = new ServiceTypeItem();
        item.setServiceTypeId(typeId);
        item.setName(name);
        item.setExtraPrice(price);
        item.setSortOrder(sort);
        item.setStatus(1);
        serviceTypeItemMapper.insert(item);
    }

    private void initCouponNewUserOnly() {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("ALTER TABLE coupon ADD COLUMN new_user_only TINYINT NOT NULL DEFAULT 0 COMMENT '0否1仅新用户' AFTER grab_mode");
            log.info("Added column new_user_only to coupon table");
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("Duplicate column")) {
                log.info("Column new_user_only already exists in coupon table");
            } else {
                log.warn("ALTER TABLE coupon add new_user_only: {}", e.getMessage());
            }
        }
        List<Coupon> coupons = couponMapper.selectList(new LambdaQueryWrapper<>());
        for (Coupon c : coupons) {
            if (c.getNewUserOnly() == null) {
                c.setNewUserOnly(c.getName() != null && c.getName().contains("新用户") ? 1 : 0);
                couponMapper.updateById(c);
            }
        }
    }
}
