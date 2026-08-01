package com.carecompanion.service;

import com.alipay.api.AlipayApiException;
import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.internal.util.AlipaySignature;
import com.alipay.api.request.AlipayTradeQueryRequest;
import com.alipay.api.request.AlipayTradeRefundRequest;
import com.alipay.api.request.AlipayTradeWapPayRequest;
import com.alipay.api.domain.AlipayTradeWapPayModel;
import com.alipay.api.response.AlipayTradeWapPayResponse;
import com.alipay.api.response.AlipayTradeQueryResponse;
import com.alipay.api.response.AlipayTradeRefundResponse;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.config.AlipayProperties;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.mapper.BizOrderMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AlipayPayService {

    private final AlipayProperties props;
    private final BizOrderMapper orderMapper;

    /**
     * 是否开启支付宝支付
     *
     * @return
     */
    public boolean isEnabled() {
        return props.isEnabled()
                && StringUtils.hasText(props.getAppId())
                && StringUtils.hasText(props.normalizedPrivateKey())
                && StringUtils.hasText(props.normalizedAlipayPublicKey());
    }

    private AlipayClient client() {
        return new DefaultAlipayClient(
                props.resolveServerUrl(),
                props.getAppId(),
                props.normalizedPrivateKey(),
                "json",
                "UTF-8",
                props.normalizedAlipayPublicKey(),
                "RSA2");
    }

    /**
     * 生成支付订单链接
     *
     * @param orderId
     * @param userId
     * @return
     */
    public String buildWapPayUrl(Long orderId, Long userId) {
        if (!isEnabled())
            throw new BusinessException("未开启支付宝支付");
        // 1、查询订单是否存在
        BizOrder o = orderMapper.selectById(orderId);
        if (o == null || !o.getUserId().equals(userId) || o.getStatus() != 0) {
            throw new BusinessException("订单不可支付");
        }
        // 2、生成支付订单链接
        return buildWapPayUrlInternal(o);
    }

    /**
     * 生成支付订单链接
     *
     * @param o
     * @return
     */
    private String buildWapPayUrlInternal(BizOrder o) {
        // 1、格式化金额
        String amount = o.getPayAmount().setScale(2, RoundingMode.HALF_UP).toPlainString();

        log.info("[支付宝] 创建支付: orderNo={}, amount={}", o.getOrderNo(), amount);

        try {
            // 2、创建支付宝支付订单
            AlipayTradeWapPayRequest request = new AlipayTradeWapPayRequest();// 创建支付订单请求
            AlipayTradeWapPayModel model = new AlipayTradeWapPayModel();// 创建支付订单模型
            model.setOutTradeNo(o.getOrderNo());
            model.setTotalAmount(amount);
            model.setSubject("陪诊帮订单");// 订单标题
            model.setProductCode("QUICK_WAP_WAY");// 手机支付固定参数
            if (props.getSellerId() != null && !props.getSellerId().isEmpty()) {
                model.setSellerId(props.getSellerId());// 卖家ID
            }
            String quitUrl = props.resolveReturnUrl();
            if (StringUtils.hasText(quitUrl)) {
                model.setQuitUrl(quitUrl);// 取消时网页地址
            }
            model.setTimeoutExpress("30m");// 超时时间
            request.setBizModel(model);// 设置支付订单模型

            request.setNotifyUrl(props.resolveNotifyUrl());// 设置通知地址，接口/api/client/pay/alipay/notify
            request.setReturnUrl(props.resolveReturnUrl());// 设置回跳地址
            // 3、执行支付订单请求，获取返回信息
            AlipayTradeWapPayResponse response = client().pageExecute(request, "GET");
            if (!response.isSuccess()) {
                log.error("[支付宝] 创建支付失败: orderNo={}, code={}, msg={}, subCode={}, subMsg={}",
                        o.getOrderNo(), response.getCode(), response.getMsg(),
                        response.getSubCode(), response.getSubMsg());
                throw new BusinessException("创建支付失败：" + response.getSubMsg());
            }
            // 4、获取支付URL
            String payUrl = response.getBody();
            log.info("[支付宝] 支付URL生成成功: orderNo={}, urlLength={}", o.getOrderNo(),
                    payUrl != null ? payUrl.length() : 0);
            return payUrl;
        } catch (AlipayApiException e) {
            log.error("[支付宝] 创建支付异常: orderNo={}, error={}", o.getOrderNo(), e.getMessage(), e);
            throw new BusinessException("创建支付失败：" + e.getMessage());
        }
    }

    public boolean verifyNotify(Map<String, String> params) {
        if (!isEnabled())
            return false;
        try {
            return AlipaySignature.rsaCheckV1(params, props.normalizedAlipayPublicKey(), "UTF-8", "RSA2");
        } catch (AlipayApiException e) {
            log.warn("alipay verify: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 支付宝退款
     * 
     * @param orderNo
     * @param amount
     * @param reason
     * @return
     */
    public String doRefund(String orderNo, BigDecimal amount, String reason) {
        if (!isEnabled()) {
            log.info("支付宝未启用，执行模拟退款: orderNo={}, amount={}", orderNo, amount);
            return "mock_refund";
        }
        try {
            //1、创建支付宝退款对象，设置退款订单号、退款金额、退款原因
            AlipayTradeRefundRequest request = new AlipayTradeRefundRequest();
            request.setBizContent("{\"out_trade_no\":\"" + orderNo + "\",\"refund_amount\":\""
                    + amount.setScale(2, RoundingMode.HALF_UP).toPlainString()
                    + "\",\"refund_reason\":\"" + (reason == null ? "用户退款" : reason) + "\"}");
            //2、执行退款请求，获取返回信息    
            AlipayTradeRefundResponse response = client().execute(request);

            if (response.isSuccess()) {
                log.info("支付宝退款成功: orderNo={}, amount={}, tradeNo={}",
                        orderNo, amount, response.getTradeNo());
                return response.getBody();
            } else {
                log.error("支付宝退款失败: orderNo={}, code={}, message={}",
                        orderNo, response.getSubCode(), response.getSubMsg());
                throw new BusinessException("支付宝退款失败：" + response.getSubMsg());
            }
        } catch (AlipayApiException e) {
            log.error("支付宝退款异常: orderNo={}, amount={}", orderNo, amount, e);
            throw new BusinessException("支付宝退款失败：" + e.getMessage());
        }
    }

    public String queryOrderStatus(String orderNo) {
        if (!isEnabled()) {
            log.warn("支付宝未启用，无法查询订单状态");
            return null;
        }
        try {
            AlipayTradeQueryRequest request = new AlipayTradeQueryRequest();
            request.setBizContent("{\"out_trade_no\":\"" + orderNo + "\"}");
            AlipayTradeQueryResponse response = client().execute(request);
            if (response.isSuccess()) {
                String tradeStatus = response.getTradeStatus();
                log.debug("查询支付宝订单状态: orderNo={}, status={}", orderNo, tradeStatus);
                return tradeStatus;
            } else {
                String subCode = response.getSubCode();
                if ("ACQ.TRADE_NOT_EXIST".equals(subCode)) {
                    log.debug("支付宝订单不存在: orderNo={}", orderNo);
                } else {
                    log.warn("查询支付宝订单失败: orderNo={}, error={}", orderNo, response.getSubMsg());
                }
                return null;
            }
        } catch (AlipayApiException e) {
            String errMsg = e.getMessage();
            if (errMsg != null && errMsg.contains("ACQ.TRADE_NOT_EXIST")) {
                log.debug("支付宝订单不存在: orderNo={}", orderNo);
            } else {
                log.error("查询支付宝订单异常: orderNo={}", orderNo, e);
            }
            return null;
        }
    }

    public boolean isOrderPaid(String orderNo) {
        String status = queryOrderStatus(orderNo);
        return "TRADE_SUCCESS".equals(status) || "TRADE_FINISHED".equals(status);
    }
}