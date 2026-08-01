package com.carecompanion.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 陪诊师收益
 */
@Data
@TableName("provider_earning")
public class ProviderEarning {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long providerId;
    private Long orderId;
    private BigDecimal amount;
    private Integer type;
    private LocalDateTime createTime;
}
