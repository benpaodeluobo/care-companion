package com.carecompanion.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableField;

@Data
@TableName("provider_withdrawal")
public class ProviderWithdrawal {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long providerId;
    private BigDecimal amount;
    private String accountName;
    private String accountNo;
    private Integer status;
    private String remark;
    private LocalDateTime createTime;

    @TableField(exist = false)
    private String providerName;

    @TableField(exist = false)
    private String providerPhone;
}
