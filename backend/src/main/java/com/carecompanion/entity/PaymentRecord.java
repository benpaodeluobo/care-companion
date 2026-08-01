package com.carecompanion.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("payment_record")
public class PaymentRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private String orderNo;
    private BigDecimal amount;
    private String channel;
    private String tradeNo;
    private Integer status;
    private LocalDateTime createTime;

    /** 管理端列表：下单用户展示名（昵称或手机号，非表字段） */
    @TableField(exist = false)
    private String payerNickname;

    /** 管理端列表：下单用户头像 URL（非表字段） */
    @TableField(exist = false)
    private String payerAvatar;
}
