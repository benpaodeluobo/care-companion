package com.carecompanion.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@TableName("biz_order")
public class BizOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long userId;
    private Long providerId;
    private Long serviceTypeId;
    private LocalDateTime serviceTime;
    private Integer serviceDuration;
    private String hospitalName;
    /** 服务城市/地区，用于统计与筛选 */
    private String serviceCity;
    /** 详细地址或院区补充 */
    private String serviceAddressDetail;
    private String contactPhone;
    private String remark;
    private BigDecimal totalAmount;
    private BigDecimal discountAmount;
    /** 加购子项目加价合计 */
    private BigDecimal serviceAddonAmount;
    /** 加购项快照 JSON */
    private String serviceAddonSnapshot;
    private BigDecimal payAmount;
    private Long userCouponId;
    private Integer status;
    private Integer payStatus;
    private LocalDateTime payTime;
    /** 进入抢单池时间；清空表示已离池。需可更新为 null，故单独策略 */
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private LocalDateTime grabPoolAt;
    private LocalDateTime serviceStartTime;
    private LocalDateTime serviceEndTime;
    /** 服务凭证图片 URL 的 JSON 数组字符串 */
    private String serviceProofUrls;
    /** 服务过程备注（师端更新） */
    private String serviceProgressNote;
    private String cancelReason;
    private BigDecimal providerIncome;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    /** 用户订单列表：是否已评价（非表字段） */
    @TableField(exist = false)
    private Boolean reviewed;

    /** 管理端列表：下单用户手机号（非表字段） */
    @TableField(exist = false)
    private String userPhone;

    /** 管理端列表/详情：用户昵称（非表字段） */
    @TableField(exist = false)
    private String userNickname;

    /** 管理端列表/详情：服务人员姓名（非表字段） */
    @TableField(exist = false)
    private String providerName;

    /** API 返回：凭证 URL 列表（由业务层从 service_proof_urls 解析，非表字段） */
    @TableField(exist = false)
    private List<String> serviceProofList;
    
    /** API 返回：服务类型名称（非表字段） */
    @TableField(exist = false)
    private String serviceTypeName;
}
