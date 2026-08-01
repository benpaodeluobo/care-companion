package com.carecompanion.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.carecompanion.entity.MessageSendLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface MessageSendLogMapper extends BaseMapper<MessageSendLog> {

    /**
     * 模板编码   发送条数   成功数量   失败数量
     *
     * @param since
     * @return
     */
    @Select("SELECT COALESCE(template_code,'') AS templateCode, COUNT(*) AS cnt, "
            + "SUM(CASE WHEN status = 0 THEN 1 ELSE 0 END) AS okCount, "
            + "SUM(CASE WHEN status = 1 THEN 1 ELSE 0 END) AS failCount "
            + "FROM message_send_log WHERE create_time >= #{since} "
            + "GROUP BY template_code ORDER BY cnt DESC")
    List<Map<String, Object>> statsByTemplateSince(@Param("since") LocalDateTime since);

//    每一天当天发了多少条、成功多少、失败多少
    @Select("SELECT DATE(create_time) AS dayLabel, COUNT(*) AS total, "
            + "SUM(CASE WHEN status = 0 THEN 1 ELSE 0 END) AS successTotal, "
            + "SUM(CASE WHEN status = 1 THEN 1 ELSE 0 END) AS failTotal "
            + "FROM message_send_log WHERE create_time >= #{since} "
            + "GROUP BY DATE(create_time) ORDER BY dayLabel")
    List<Map<String, Object>> volumeByDaySince(@Param("since") LocalDateTime since);
}
