package com.carecompanion.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserCouponUsageRow {
    private Long id;
    private Long userId;
    private String userPhone;
    private Long couponId;
    private String couponName;
    private Integer status;
    private Long orderId;
    private String orderNo;
    private LocalDateTime grabTime;
    private LocalDateTime usedTime;
}
