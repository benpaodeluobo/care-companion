package com.carecompanion.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.carecompanion.entity.BizUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

@Mapper
public interface BizUserMapper extends BaseMapper<BizUser> {

    @Select("SELECT COUNT(*) FROM biz_user WHERE create_time >= #{since}")
    long countSince(@Param("since") LocalDateTime since);
}
