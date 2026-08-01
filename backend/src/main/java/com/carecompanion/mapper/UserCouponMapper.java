package com.carecompanion.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.dto.UserCouponUsageRow;
import com.carecompanion.entity.UserCoupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

@Mapper
public interface UserCouponMapper extends BaseMapper<UserCoupon> {
    //动态 SQL

    @Select("<script>SELECT uc.id, uc.user_id AS userId, u.phone AS userPhone, uc.coupon_id AS couponId, c.name AS couponName, "
            + "uc.status, uc.order_id AS orderId, bo.order_no AS orderNo, uc.grab_time AS grabTime, uc.used_time AS usedTime "
            + "FROM user_coupon uc LEFT JOIN biz_user u ON uc.user_id = u.id LEFT JOIN coupon c ON uc.coupon_id = c.id "
            + "LEFT JOIN biz_order bo ON uc.order_id = bo.id "
            + "<where>"
            + "<if test='phone != null and phone != \"\"'>AND u.phone LIKE CONCAT('%', #{phone}, '%')</if>"
            + "<if test='status != null'>AND uc.status = #{status}</if>"
            + "</where> ORDER BY uc.grab_time DESC</script>")
    IPage<UserCouponUsageRow> selectUsagePage(Page<UserCouponUsageRow> page,
                                              @Param("status") Integer status,
                                              @Param("phone") String phone);

    /**
     * 已核销（status=1）记录，按核销时间倒序
     */
    @Select("<script>SELECT uc.id, uc.user_id AS userId, u.phone AS userPhone, uc.coupon_id AS couponId, c.name AS couponName, "
            + "uc.status, uc.order_id AS orderId, bo.order_no AS orderNo, uc.grab_time AS grabTime, uc.used_time AS usedTime "
            + "FROM user_coupon uc LEFT JOIN biz_user u ON uc.user_id = u.id LEFT JOIN coupon c ON uc.coupon_id = c.id "
            + "LEFT JOIN biz_order bo ON uc.order_id = bo.id "
            + "WHERE uc.status = 1 "
            + "<if test='phone != null and phone != \"\"'>AND u.phone LIKE CONCAT('%', #{phone}, '%')</if>"
            + "<if test='orderNo != null and orderNo != \"\"'>AND bo.order_no LIKE CONCAT('%', #{orderNo}, '%')</if>"
            + "<if test='couponName != null and couponName != \"\"'>AND c.name LIKE CONCAT('%', #{couponName}, '%')</if>"
            + "<if test='usedBegin != null'>AND uc.used_time &gt;= #{usedBegin}</if>"
            + "<if test='usedEnd != null'>AND uc.used_time &lt;= #{usedEnd}</if>"
            + "ORDER BY uc.used_time DESC</script>")
    IPage<UserCouponUsageRow> selectVerifyPage(Page<UserCouponUsageRow> page,
                                               @Param("phone") String phone,
                                               @Param("orderNo") String orderNo,
                                               @Param("couponName") String couponName,
                                               @Param("usedBegin") LocalDateTime usedBegin,
                                               @Param("usedEnd") LocalDateTime usedEnd);
}
