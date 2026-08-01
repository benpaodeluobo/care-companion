package com.carecompanion.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.entity.MessageSendLog;
import com.carecompanion.entity.MessageTemplate;
import com.carecompanion.mapper.MessageSendLogMapper;
import com.carecompanion.mapper.MessageTemplateMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 验证码与通知类邮件。发送成功/失败均写入 message_send_log，支持消息模板。
 */
@Slf4j
@Service
public class VerificationMailSender {

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Autowired
    private MessageSendLogMapper sendLogMapper;

    @Autowired
    private MessageTemplateMapper templateMapper;

    @Value("${spring.mail.username:}")
    private String mailFrom;

    @Value("${carecompanion.mail.subject-prefix:陪诊帮}")
    private String subjectPrefix;

    /**
     * 按消息模板编码发送（从 message_template 表读取模板内容并替换 {占位符}）。
     *
     * @param to           收件人邮箱
     * @param subjectLine  邮件标题（不含前缀）
     * @param templateCode 消息模板编码，如 order_paid / order_created
     * @param params       模板占位符键值对，如 {"orderNo":"PZ001","amount":"199.99"}
     */
    public void sendByTemplate(String to, String subjectLine, String templateCode, Map<String, String> params) {
        // 1、查询消息模板
        MessageTemplate t = templateMapper.selectOne(
                new LambdaQueryWrapper<MessageTemplate>().eq(MessageTemplate::getCode, templateCode));
        if (t == null) {
            log.warn("消息模板不存在 code={}", templateCode);
            throw new BusinessException("消息模板不存在: " + templateCode);
        }
        // 2、替换模板占位符
        String body = t.getContent();
        if (params != null) {
            for (Map.Entry<String, String> e : params.entrySet()) {
                body = body.replace("{" + e.getKey() + "}", e.getValue() != null ? e.getValue() : "");
            }
        }
        // 3、发送邮件
        doSend(to, subjectLine, body, templateCode);
    }

    /**
     * 发送邮箱验证码（使用 verify_code 模板）。
     */
    public void sendVerificationCode(String to, String code, String sceneTitle) {
        if (mailSender == null || mailFrom == null || mailFrom.isBlank()) {
            log.info("[邮箱验证码/未配置SMTP] {} to={} code={}", sceneTitle, to, code);
            return;
        }
        // 优先使用消息模板，不存在则用硬编码兜底
        MessageTemplate t = templateMapper.selectOne(
                new LambdaQueryWrapper<MessageTemplate>().eq(MessageTemplate::getCode, "verify_code"));
        String body;
        if (t != null) {
            body = t.getContent().replace("{code}", code);
        } else {
            body = "您的验证码为：" + code + "\n\n5 分钟内有效，请勿告知他人。\n\n如非本人操作请忽略本邮件。";
        }
        doSend(to, sceneTitle, body, "verify_code");
    }

    /**
     * 发送纯文本通知邮件（不依赖消息模板，自由正文）。
     */
    public void sendPlainNotification(String to, String subjectLine, String plainBody) {
        doSend(to, subjectLine, plainBody == null ? "" : plainBody, null);
    }

    /**
     * @param to           收件人邮箱
     * @param subjectLine  邮件标题（不含前缀）
     * @param body         邮件正文
     * @param templateCode 消息模板编码，可为 null
     */
    private void doSend(String to, String subjectLine, String body, String templateCode) {
        // 1、拼接邮件主题
        String subject = subjectPrefix + " · " + subjectLine;

        if (mailSender == null || mailFrom == null || mailFrom.isBlank()) {
            log.info("[邮件/未配置SMTP] subject={} to={}", subjectLine, to);
            return;
        }
        // 2、搭建发送日志
        MessageSendLog logRow = new MessageSendLog();
        logRow.setChannel("email");
        logRow.setTarget(to);
        logRow.setTemplateCode(templateCode != null ? templateCode : "");
        logRow.setContent(body.length() > 500 ? body.substring(0, 500) : body);

        try {
            // 3、创建邮箱消息对象
            SimpleMailMessage m = new SimpleMailMessage();
            m.setFrom(mailFrom);
            m.setTo(to);
            m.setSubject(subject);
            m.setText(body);
            // 5、发送邮件
            mailSender.send(m);
            // 6、写入发送日志
            LocalDateTime now = LocalDateTime.now();
            logRow.setStatus(0);
            logRow.setDeliveredAt(now);
            logRow.setClickedAt(now);

            sendLogMapper.insert(logRow);
        } catch (Exception e) {
            log.error("邮件发送失败 to={}", to, e);
            logRow.setStatus(1);
            String msg = e.getMessage() == null ? "error" : e.getMessage();
            logRow.setErrorMsg(msg.length() > 255 ? msg.substring(0, 255) : msg);
            sendLogMapper.insert(logRow);
            throw new BusinessException("邮件发送失败，请稍后再试或联系管理员检查邮箱配置");
        }
    }
}
