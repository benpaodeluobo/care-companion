package com.carecompanion.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("message_send_log")
public class MessageSendLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String channel;
    private String templateCode;
    private String target;
    private String content;
    private Integer status;
    /** 通道确认送达（如 SMTP 提交成功）；失败记录为空 */
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private LocalDateTime deliveredAt;
    /** 管理端演示标记 */
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private LocalDateTime clickedAt;
    private String errorMsg;
    private LocalDateTime createTime;
}
