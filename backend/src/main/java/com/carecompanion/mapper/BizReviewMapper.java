package com.carecompanion.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.carecompanion.entity.BizReview;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Mapper
public interface BizReviewMapper extends BaseMapper<BizReview> {
    /**
     * 统计所有评论数
     * @return 评论数
     */
    @Select("SELECT COUNT(*) FROM biz_review")
    long countAll();
    /**
     * 统计所有评论的平均分
     * @return 平均分
     */
    @Select("SELECT AVG(score) FROM biz_review")
    BigDecimal avgScore();
    /**
     * 统计陪诊师历史均分
     * @param providerId 陪诊师ID
     * @return 历史均分
     */
    @Select("SELECT AVG(score) FROM biz_review WHERE provider_id = #{providerId}")
    BigDecimal avgScoreByProvider(Long providerId);
    /**
     * 统计用户历史均分
     * @param userId 用户ID
     * @return 历史均分
     */
    @Select("SELECT COUNT(*) FROM biz_review WHERE user_id = #{userId}")
    long countByUserId(@Param("userId") Long userId);
    /**
     * 统计用户历史均分
     * @param userId 用户ID
     * @return 历史均分
     */
    @Select("SELECT AVG(score) FROM biz_review WHERE user_id = #{userId}")
    BigDecimal avgScoreByUserId(@Param("userId") Long userId);
    /**
     * 统计用户历史均分
     * @param userId 用户ID
     * @return 历史均分
     */
    @Select("SELECT score AS score, COUNT(*) AS cnt FROM biz_review WHERE user_id = #{userId} GROUP BY score")
    List<Map<String, Object>> countGroupByScoreForUser(@Param("userId") Long userId);
}
