package com.carecompanion.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("refund_record")
public class RefundRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;

    private Long snapshotUserCouponId;// 用户优惠券ID
    private BigDecimal amount;// 退款金额
    private String reason;// 申请退款原因
    private Integer status;// 0待处理 1审核通过 2审核拒绝 3退款成功 4退款失败
    private String auditRemark;// 审核备注
    private LocalDateTime createTime;// 创建时间
    private LocalDateTime updateTime;// 更新时间

    @TableField(exist = false)
    private String orderNo;
}
