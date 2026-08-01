package com.carecompanion.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("biz_review")
public class BizReview {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long userId;
    private Long providerId;
    private Integer score;
    private String content;
    private LocalDateTime createTime;

    @TableField(exist = false)
    private String userPhone;

    @TableField(exist = false)
    private String userNickname;

    @TableField(exist = false)
    private String providerName;

    /** 展示用：服务者手机号 */
    @TableField(exist = false)
    private String providerPhone;

    @TableField(exist = false)
    private String orderNo;
}
