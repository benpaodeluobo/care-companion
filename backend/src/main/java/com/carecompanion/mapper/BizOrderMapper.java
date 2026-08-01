package com.carecompanion.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.entity.BizOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface BizOrderMapper extends BaseMapper<BizOrder> {

    List<Map<String, Object>> countGroupByStatusForUser(@Param("userId") Long userId);

    long countPendingReviewForUser(@Param("userId") Long userId);

    IPage<BizOrder> selectPendingReviewPage(Page<BizOrder> page, @Param("userId") Long userId);

    List<Map<String, Object>> countGroupByServiceCity();

    long countDistinctOrderUsersSince(@Param("since") LocalDateTime since);

    /**
     * 统计陪诊师已完成订单数
     * @param providerId 陪诊师ID
     * @return 已完成订单数
     */
    long countCompletedOrdersByProvider(@Param("providerId") Long providerId);

    /** 统计时间窗口内下单 ≥2 次的用户数（简易复购/留存指标） */
    long countRepeatOrderUsersSince(@Param("since") LocalDateTime since);

    long countOrdersCreatedSince(@Param("since") LocalDateTime since);

    long countPaidOrdersSince(@Param("since") LocalDateTime since);

    BigDecimal sumPaidAmountSince(@Param("since") LocalDateTime since);

    List<Map<String, Object>> countGroupByStatusSince(@Param("since") LocalDateTime since);
//        按天分组统计订单数据   统计指定时间范围内，每天的总订单数、已支付订单数和已支付金额，并按日期排序返回。
    List<Map<String, Object>> ordersVolumeByDaySince(@Param("since") LocalDateTime since);

    List<Map<String, Object>> countGroupByServiceCitySince(@Param("since") LocalDateTime since);
}
