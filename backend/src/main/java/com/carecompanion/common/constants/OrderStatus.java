package com.carecompanion.common.constants;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum OrderStatus {
    WAIT_PAY(0, "待支付"),
    WAIT_GRAB(1, "待抢单"),
    DISPATCHING(2, "派单中"),
    WAIT_SERVICE(3, "待服务"),
    IN_SERVICE(4, "服务中"),
    COMPLETED(5, "已完成"),
    CANCELLED(6, "已取消"),
    REFUNDING(7, "退款中");

    private final int code;
    private final String label;

    public static String labelOf(int code) {
        for (OrderStatus s : values()) {
            if (s.code == code) return s.label;
        }
        return "";
    }
}
