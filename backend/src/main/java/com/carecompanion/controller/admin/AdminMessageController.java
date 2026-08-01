package com.carecompanion.controller.admin;

import cn.hutool.core.lang.Validator;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.entity.MessageSendLog;
import com.carecompanion.entity.MessageTemplate;
import com.carecompanion.mapper.MessageSendLogMapper;
import com.carecompanion.mapper.MessageTemplateMapper;
import com.carecompanion.service.VerificationMailSender;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端消息模板
 */
@RestController
@RequestMapping("/admin/message")
@RequiredArgsConstructor
public class AdminMessageController {
    private final MessageTemplateMapper mapper;
    private final MessageSendLogMapper sendLogMapper;
    private final VerificationMailSender mailSender;

    @GetMapping("/template/page")
    public R<?> page(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return R.ok(mapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<>()));
    }

    @PostMapping("/template")
    public R<?> save(@RequestBody MessageTemplate t) {
        if (t.getId() == null) mapper.insert(t);
        else mapper.updateById(t);
        return R.ok();
    }

    @DeleteMapping("/template/{id}")
    public R<?> del(@PathVariable Long id) {
        mapper.deleteById(id);
        return R.ok();
    }

    @GetMapping("/send-log/page")
    public R<?> sendLogPage(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return R.ok(sendLogMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<MessageSendLog>().orderByDesc(MessageSendLog::getCreateTime)));
    }

    /**
     * 近 30 天发送成功/失败条数简易送达统计
     */
    @GetMapping("/stats")
    public R<Map<String, Object>> stats() {
        LocalDateTime since = LocalDateTime.now().minusDays(30);
//        成功条数量
        long ok = sendLogMapper.selectCount(new LambdaQueryWrapper<MessageSendLog>().ge(MessageSendLog::getCreateTime, since).eq(MessageSendLog::getStatus, 0));
//        失败数量
        long fail = sendLogMapper.selectCount(new LambdaQueryWrapper<MessageSendLog>().ge(MessageSendLog::getCreateTime, since).eq(MessageSendLog::getStatus, 1));
        Map<String, Object> m = new HashMap<>();
        m.put("last30dSuccess", ok);
        m.put("last30dFailed", fail);
        m.put("last30dTotal", ok + fail);
//        成功率
        m.put("successRate", ok + fail == 0 ? null : Math.round(10000.0 * ok / (ok + fail)) / 100.0);
//        模板编码   发送条数   成功数量   失败数量
        m.put("byTemplate", sendLogMapper.statsByTemplateSince(since));
//        点击数
        long clicked30 = sendLogMapper.selectCount(new LambdaQueryWrapper<MessageSendLog>().ge(MessageSendLog::getCreateTime, since).isNotNull(MessageSendLog::getClickedAt));
        m.put("last30dClicked", clicked30);
//        点击率
        m.put("clickRate", ok == 0 ? null : BigDecimal.valueOf(100.0 * clicked30 / ok).setScale(2, RoundingMode.HALF_UP).doubleValue());
        return R.ok(m);
    }

    /**
     * 消息统计分析：总发送条数  发送成功数  发送失败数  已送达数  已点击数  送达率   点击率
     * 送达率 = 有送达时间的记录数 / 发送尝试总数；点击率 = 已点击数 / 发送成功数。
     */
    @GetMapping("/analytics")
    public R<Map<String, Object>> analytics(@RequestParam(defaultValue = "30") int days) {
        int d = Math.min(366, Math.max(1, days));
        LocalDateTime since = LocalDateTime.now().minusDays(d);//开始时间
//统计【总发送条数】
        long total = sendLogMapper.selectCount(new LambdaQueryWrapper<MessageSendLog>().ge(MessageSendLog::getCreateTime, since));
//统计【发送成功数】
        long success = sendLogMapper.selectCount(new LambdaQueryWrapper<MessageSendLog>().ge(MessageSendLog::getCreateTime, since).eq(MessageSendLog::getStatus, 0));
//统计【发送失败数】
        long failed = sendLogMapper.selectCount(new LambdaQueryWrapper<MessageSendLog>().ge(MessageSendLog::getCreateTime, since).eq(MessageSendLog::getStatus, 1));
//统计【已送达数】
        long delivered = sendLogMapper.selectCount(new LambdaQueryWrapper<MessageSendLog>().ge(MessageSendLog::getCreateTime, since).isNotNull(MessageSendLog::getDeliveredAt));
// 统计【已点击数】
        long clicked = sendLogMapper.selectCount(new LambdaQueryWrapper<MessageSendLog>().ge(MessageSendLog::getCreateTime, since).isNotNull(MessageSendLog::getClickedAt));
//计算【送达率】  已送达数 ÷ 总发送数 × 100%
        Double deliveryRatePct = total == 0 ? null : BigDecimal.valueOf(100.0 * delivered / total).setScale(2, RoundingMode.HALF_UP).doubleValue();
//计算【点击率】
        Double clickRatePct = success == 0 ? null : BigDecimal.valueOf(100.0 * clicked / success).setScale(2, RoundingMode.HALF_UP).doubleValue();
//        每一天当天发了多少条、成功多少、失败多少
        List<Map<String, Object>> volumeByDay = sendLogMapper.volumeByDaySince(since);
        Map<String, Object> out = new HashMap<>();
        out.put("days", d);
        out.put("sendTotal", total);//【总发送条数】
        out.put("sendSuccess", success);//【发送成功数】
        out.put("sendFailed", failed);//【发送失败数】
        out.put("deliveredCount", delivered);//【已送达数】
        out.put("clickedCount", clicked);//【已点击数】
        out.put("deliveryRatePct", deliveryRatePct);//【送达率】
        out.put("clickRatePct", clickRatePct);//【点击率】
        out.put("volumeByDay", volumeByDay);//每一天当天发了多少条、成功多少、失败多少
        out.put("byTemplate", sendLogMapper.statsByTemplateSince(since));//模板编码   发送条数   成功数量   失败数量
        return R.ok(out);
    }

    /**
     * 演示：将一条发送成功记录标记为已点击，用于验证点击率统计
     */
    @PostMapping("/send-log/{id}/record-click")
    public R<?> recordClick(@PathVariable Long id) {
        MessageSendLog row = sendLogMapper.selectById(id);
        if (row == null) {
            throw new BusinessException("记录不存在");
        }
        if (row.getStatus() == null || row.getStatus() != 0) {
            throw new BusinessException("仅发送成功的记录可标记点击");
        }
        if (row.getClickedAt() != null) {
            return R.ok();
        }

        row.setClickedAt(LocalDateTime.now());
        sendLogMapper.updateById(row);
        return R.ok();
    }

    /**
     * 邮件通知
     */
    @PostMapping("/send-email-demo")
    public R<?> sendEmailDemo(@RequestBody SendEmailDemoBody body) {
        if (body.getEmail() == null || body.getEmail().isBlank()) {
            throw new BusinessException("邮箱不能为空");
        }
        String email = body.getEmail().trim().toLowerCase();
        if (!Validator.isEmail(email)) {
            throw new BusinessException("邮箱格式不正确");
        }
//        根据模板编码查询消息模板
        MessageTemplate t = null;
        if (body.getTemplateCode() != null && !body.getTemplateCode().isBlank()) {
            t = mapper.selectOne(new LambdaQueryWrapper<MessageTemplate>().eq(MessageTemplate::getCode, body.getTemplateCode()));
        }
//        确定邮件正文内容
        String text = t != null ? t.getContent() : body.getContent();
        if (text == null || text.isBlank()) {
            throw new BusinessException("请填写模板编码或自定义内容");
        }
//      内容<=500
        String preview = text.length() > 500 ? text.substring(0, 500) : text;

        MessageSendLog row = new MessageSendLog();
        row.setChannel("email");
        row.setTemplateCode(body.getTemplateCode() == null ? "" : body.getTemplateCode());
        row.setTarget(email);
        row.setContent(preview);

        try {

            mailSender.sendPlainNotification(email, "平台通知", text.trim());
            row.setStatus(0);
            LocalDateTime now = LocalDateTime.now();
            row.setDeliveredAt(now);
            sendLogMapper.insert(row);

        } catch (Exception e) {
            row.setStatus(1);
            String msg = e.getMessage() == null ? "error" : e.getMessage();
            row.setErrorMsg(msg.length() > 255 ? msg.substring(0, 255) : msg);
            sendLogMapper.insert(row);
            return R.fail(e.getMessage());
        }
        return R.ok();
    }

    @Data
    public static class SendEmailDemoBody {
        private String email;
        private String templateCode;
        private String content;
    }
}
