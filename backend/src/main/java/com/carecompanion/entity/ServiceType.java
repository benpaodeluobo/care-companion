package com.carecompanion.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("service_type")
public class ServiceType {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String subtitle;
    /** 列表/详情封面图：OSS 完整 URL 或 /files/... */
    private String coverUrl;
    private String icon;
    private BigDecimal price;
    private Integer durationHours;
    private String description;
    private Integer sortOrder;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
