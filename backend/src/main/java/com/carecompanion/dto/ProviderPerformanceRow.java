package com.carecompanion.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProviderPerformanceRow {
    private Long providerId;
    private String realName;
    private String phone;
    private Integer level;
    private Long completedOrders;
    private BigDecimal avgScore;
    private Long reviewCount;
    /** biz_provider.total_earning 账面字段 */
    private BigDecimal totalEarning;
}
