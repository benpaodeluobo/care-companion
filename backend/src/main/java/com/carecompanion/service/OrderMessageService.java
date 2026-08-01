package com.carecompanion.service;

import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.BizProvider;
import com.carecompanion.entity.BizUser;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.mapper.BizUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderMessageService {

    private final BizOrderMapper orderMapper;
    private final BizUserMapper userMapper;
    private final BizProviderMapper providerMapper;
    private final VerificationMailSender mailSender;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public void sendOrderCreateNotification(Long orderId) {
        BizOrder order = orderMapper.selectById(orderId);
        if (order == null) return;

        BizUser user = userMapper.selectById(order.getUserId());
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) return;

        Map<String, String> params = new HashMap<>();
        params.put("orderNo", order.getOrderNo());
        params.put("serviceType", getServiceTypeName(order.getServiceTypeId()));
        params.put("serviceTime", order.getServiceTime() != null ? order.getServiceTime().format(DATE_TIME_FORMATTER) : "未指定");
        params.put("hospitalName", order.getHospitalName());
        params.put("amount", order.getPayAmount() != null ? order.getPayAmount().toString() : "0.00");

        mailSender.sendByTemplate(user.getEmail(), "订单创建成功通知", "order_created", params);
    }

    /**
     *
     * 发送订单支付邮件通知
     *
     * @param orderId
     */
    public void sendOrderPayNotification(Long orderId) {
        // 1、查询订单
        BizOrder order = orderMapper.selectById(orderId);
        if (order == null) return;
        // 2、查询用户
        BizUser user = userMapper.selectById(order.getUserId());
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) return;
        // 3、构建邮件参数
        Map<String, String> params = new HashMap<>();
        params.put("orderNo", order.getOrderNo());
        params.put("amount", order.getPayAmount() != null ? order.getPayAmount().toString() : "0.00");
        params.put("payTime", order.getPayTime() != null ? order.getPayTime().format(DATE_TIME_FORMATTER) : "");
        // 4、发送邮件通知
        mailSender.sendByTemplate(user.getEmail(), "订单支付成功通知", "order_paid", params);
    }

    /**
     * 发送订单已经被抢通知
     *
     * @param orderId
     */
    public void sendOrderAssignNotification(Long orderId) {
//        当前订单
        BizOrder order = orderMapper.selectById(orderId);
        if (order == null || order.getProviderId() == null) {
            log.warn("sendOrderAssignNotification: order {} is null or has no provider, skip", orderId);
            return;
        }

        log.info("sendOrderAssignNotification: orderId={}, providerId={}", orderId, order.getProviderId());
//          当前陪诊师，信息
        BizProvider provider = providerMapper.selectById(order.getProviderId());
        String providerName = provider != null ? provider.getRealName() : "服务人员";
        String providerPhone = provider != null ? provider.getPhone() : "";
//          订单用户信息
        BizUser user = userMapper.selectById(order.getUserId());
        if (user != null && user.getEmail() != null && !user.getEmail().isBlank()) {
//            组成消息map
            Map<String, String> userParams = new HashMap<>();
            userParams.put("orderNo", order.getOrderNo());
            userParams.put("providerName", providerName);
            userParams.put("providerPhone", providerPhone);
            userParams.put("serviceTime", order.getServiceTime() != null ? order.getServiceTime().format(DATE_TIME_FORMATTER) : "未指定");
            userParams.put("hospitalName", order.getHospitalName());

            log.info("sendOrderAssignNotification: sending email to user {}, email={}", user.getId(), user.getEmail());
//            发送邮箱
            mailSender.sendByTemplate(user.getEmail(), "订单已分配通知", "order_assigned_user", userParams);
        } else {
            log.warn("sendOrderAssignNotification: user {} has no email or email is blank, skip user notification", order.getUserId());
        }

        if (provider != null && provider.getEmail() != null && !provider.getEmail().isBlank()) {
            Map<String, String> providerParams = new HashMap<>();
            providerParams.put("orderNo", order.getOrderNo());
            providerParams.put("serviceType", getServiceTypeName(order.getServiceTypeId()));
            providerParams.put("serviceTime", order.getServiceTime() != null ? order.getServiceTime().format(DATE_TIME_FORMATTER) : "未指定");
            providerParams.put("hospitalName", order.getHospitalName());
            providerParams.put("serviceAddress", order.getServiceAddressDetail());
            providerParams.put("contactPhone", order.getContactPhone());

            log.info("sendOrderAssignNotification: sending email to provider {}, email={}", provider.getId(), provider.getEmail());
            mailSender.sendByTemplate(provider.getEmail(), "新订单分配通知", "order_assigned_provider", providerParams);
        } else {
            log.warn("sendOrderAssignNotification: provider {} has no email or email is blank, skip provider notification", order.getProviderId());
        }
    }

    public void sendOrderCompleteNotification(Long orderId) {
        BizOrder order = orderMapper.selectById(orderId);
        if (order == null) return;

        BizUser user = userMapper.selectById(order.getUserId());
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) return;

        Map<String, String> params = new HashMap<>();
        params.put("orderNo", order.getOrderNo());
        params.put("serviceType", getServiceTypeName(order.getServiceTypeId()));
        params.put("serviceTime", order.getServiceTime() != null ? order.getServiceTime().format(DATE_TIME_FORMATTER) : "未指定");
        params.put("hospitalName", order.getHospitalName());
        params.put("amount", order.getPayAmount() != null ? order.getPayAmount().toString() : "0.00");

        mailSender.sendByTemplate(user.getEmail(), "服务完成通知", "order_completed", params);
    }

    private String getServiceTypeName(Long serviceTypeId) {
        return "陪诊服务";
    }
}
