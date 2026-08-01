package com.carecompanion.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("service_type_item")
public class ServiceTypeItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long serviceTypeId;
    private String name;
    private BigDecimal extraPrice;
    private Integer sortOrder;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
