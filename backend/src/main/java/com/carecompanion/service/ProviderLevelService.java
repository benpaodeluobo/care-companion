package com.carecompanion.service;

import com.carecompanion.entity.BizProvider;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.mapper.BizReviewMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * 根据已完成订单数与历史均分，自动计算服务人员等级（阈值来自 system_config，支持升降级）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProviderLevelService {

    private final BizProviderMapper providerMapper;
    private final BizOrderMapper orderMapper;
    private final BizReviewMapper reviewMapper;
    private final SystemConfigService configService;

    /**
     * 重新计算陪诊师等级
     * 
     * @param providerId 陪诊师ID
     */
    public void recalculateLevel(Long providerId) {
        if (providerId == null) {
            return;
        }
        // 1、查询陪诊师信息
        BizProvider p = providerMapper.selectById(providerId);
        if (p == null || p.getCertStatus() == null || p.getCertStatus() != 1) {
            return;
        }
        // 2、查询已完成订单数
        long completed = orderMapper.countCompletedOrdersByProvider(providerId);
        // 3、查询历史均分
        BigDecimal avg = reviewMapper.avgScoreByProvider(providerId);
        double avgScore = avg == null ? 5.0 : avg.doubleValue();
        // 4、升值中级高级的订单数量、均分
        int l2o = configService.getInt("provider_level_2_min_orders", 5);
        double l2s = configService.getDecimal("provider_level_2_min_avg_score", new BigDecimal("4.0")).doubleValue();
        int l3o = configService.getInt("provider_level_3_min_orders", 30);
        double l3s = configService.getDecimal("provider_level_3_min_avg_score", new BigDecimal("4.7")).doubleValue();
        // 5、根据订单数与均分判断目标等级
        int target = 1;
        if (completed >= l3o && avgScore + 1e-6 >= l3s) {
            target = 3;
        } else if (completed >= l2o && avgScore + 1e-6 >= l2s) {
            target = 2;
        }
        // 6、更新等级
        int cur = p.getLevel() == null ? 1 : p.getLevel();
        // 7、更新等级
        if (target != cur) {
            p.setLevel(target);
            providerMapper.updateById(p);
            log.info("provider {} level changed {} -> {} (completed={}, avgScore={})", providerId, cur, target,
                    completed, avgScore);
        }
    }
}
