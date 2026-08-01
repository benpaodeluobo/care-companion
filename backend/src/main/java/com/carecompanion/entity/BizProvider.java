package com.carecompanion.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("biz_provider")
public class BizProvider {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String phone;
    private String email;
    private String password;
    private String realName;
    /** 头像：OSS 完整 URL*/
    private String avatar;
    private String idCard;
    /** 认证凭证照片：OSS 完整 URL*/
    private String certPhotoUrl;
    private Integer certStatus;//认证状态 0待审1通过2拒绝
    private String certRemark;//认证备注
    private Integer level;//等级
    private Integer status;//状态 0:禁用 1:正常
    private BigDecimal totalEarning;//总收益
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
