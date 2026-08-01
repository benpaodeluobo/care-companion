package com.carecompanion.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.carecompanion.entity.PaymentRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface PaymentRecordMapper extends BaseMapper<PaymentRecord> {

    /**
     * 按天统计，从指定月份 到现在
     *
     * @param since
     * @return
     */
    @Select("SELECT DATE(create_time) AS statDate, COALESCE(SUM(amount),0) AS payAmount, COUNT(*) AS payCount "
            + "FROM payment_record WHERE status = 1 AND create_time >= #{since} "
            + "GROUP BY DATE(create_time) ORDER BY statDate ASC")
    List<Map<String, Object>> dailyPaySummarySince(@Param("since") LocalDateTime since);

    /**
     * 按月统计，从指定年份 到现在
     *
     * @param since
     * @return
     */
    @Select("SELECT DATE_FORMAT(create_time, '%Y-%m') AS statMonth, COALESCE(SUM(amount),0) AS payAmount, COUNT(*) AS payCount "
            + "FROM payment_record WHERE status = 1 AND create_time >= #{since} "
            + "GROUP BY DATE_FORMAT(create_time, '%Y-%m') ORDER BY statMonth ASC")
    List<Map<String, Object>> monthlyPaySummarySince(@Param("since") LocalDateTime since);

    /**
     * 按年统计，从指定年份 到现在
     *
     * @param since
     * @return
     */
    @Select("SELECT YEAR(create_time) AS statYear, COALESCE(SUM(amount),0) AS payAmount, COUNT(*) AS payCount "
            + "FROM payment_record WHERE status = 1 AND create_time >= #{since} "
            + "GROUP BY YEAR(create_time) ORDER BY statYear ASC")
    List<Map<String, Object>> yearlyPaySummarySince(@Param("since") LocalDateTime since);

    /**
     * 按天统计，查询 开始日期-结束日期 区间
     *
     * @param begin
     * @param endExclusive
     * @return
     */
    @Select("SELECT DATE(create_time) AS statDate, COALESCE(SUM(amount),0) AS payAmount, COUNT(*) AS payCount "
            + "FROM payment_record WHERE status = 1 AND create_time >= #{begin} AND create_time < #{endExclusive} "
            + "GROUP BY DATE(create_time) ORDER BY statDate ASC")
    List<Map<String, Object>> dailyPaySummaryRange(@Param("begin") LocalDateTime begin,
                                                   @Param("endExclusive") LocalDateTime endExclusive);

    /**
     * 按月统计，查询 开始月份-结束月份 区间
     *
     * @param begin
     * @param endExclusive
     * @return
     */
    @Select("SELECT DATE_FORMAT(create_time, '%Y-%m') AS statMonth, COALESCE(SUM(amount),0) AS payAmount, COUNT(*) AS payCount "
            + "FROM payment_record WHERE status = 1 AND create_time >= #{begin} AND create_time < #{endExclusive} "
            + "GROUP BY DATE_FORMAT(create_time, '%Y-%m') ORDER BY statMonth ASC")
    List<Map<String, Object>> monthlyPaySummaryRange(@Param("begin") LocalDateTime begin,
                                                     @Param("endExclusive") LocalDateTime endExclusive);

    /**
     * 按年统计，查询 开始年份-结束年份 区间
     *
     * @param begin
     * @param endExclusive
     * @return
     */
    @Select("SELECT YEAR(create_time) AS statYear, COALESCE(SUM(amount),0) AS payAmount, COUNT(*) AS payCount "
            + "FROM payment_record WHERE status = 1 AND create_time >= #{begin} AND create_time < #{endExclusive} "
            + "GROUP BY YEAR(create_time) ORDER BY statYear ASC")
    List<Map<String, Object>> yearlyPaySummaryRange(@Param("begin") LocalDateTime begin,
                                                    @Param("endExclusive") LocalDateTime endExclusive);
}
