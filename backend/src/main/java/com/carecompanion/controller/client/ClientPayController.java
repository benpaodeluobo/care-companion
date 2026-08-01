package com.carecompanion.controller.client;

import com.carecompanion.common.api.R;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.config.AlipayProperties;
import com.carecompanion.service.AlipayPayService;
import com.carecompanion.service.OrderService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/client/pay")
@RequiredArgsConstructor
public class ClientPayController {

    private final OrderService orderService;
    private final AlipayPayService alipayPayService;
    private final AlipayProperties alipayProperties;
    private final Map<String, UrlTicket> alipayUrlTickets = new ConcurrentHashMap<>();
    @Value("${carecompanion.pay.mock-enabled:false}")
    private boolean mockPayEnabled;
    @Value("${carecompanion.wechat.pay.enabled:false}")
    private boolean wechatPayEnabled;

    private Long uid(Authentication a) {
        return (Long) a.getPrincipal();
    }

    /**
     * 加载支付渠道
     *
     * @return
     */
    @GetMapping("/channel")
    public R<Map<String, Object>> channel() {
        Map<String, Object> m = new HashMap<>();
        m.put("alipayEnabled", alipayPayService.isEnabled());// 是否开启支付宝支付
        m.put("mockEnabled", mockPayEnabled);// 是否开启模拟支付
        m.put("wechatPayEnabled", wechatPayEnabled);
        return R.ok(m);
    }

    /**
     * 创建支付宝订单
     *
     * @param auth
     * @param request
     * @param b
     * @return
     */
    @PostMapping("/alipay/webpay")
    public R<Map<String, String>> alipayWebPay(Authentication auth, HttpServletRequest request,
                                               @RequestBody PayBody b) {
        // 1、生成支付订单链接
        String payUrl = alipayPayService.buildWapPayUrl(b.getOrderId(), uid(auth));
        // 2、生成加密连接  防止他人直接访问支付链接
        String ticket = UUID.randomUUID().toString().replace("-", "");
//        3、ticket 和支付链接 绑定存入Map，5 分钟过期。防止连接被窃取
        alipayUrlTickets.put(ticket, new UrlTicket(payUrl, LocalDateTime.now().plusMinutes(5)));
        //4、获取外网访问地址
        String base = resolvePublicBaseUrl(request);
        // 5、返回加密连接
        String url = base + "/client/pay/alipay/form-page/" + ticket;
        return R.ok(Map.of("payUrl", url));
    }

    /**
     * 加密链接跳转真实链接
     *
     * @param ticket
     * @return
     */
    @GetMapping("/alipay/form-page/{ticket}")
    public ResponseEntity<Void> alipayFormPage(@PathVariable String ticket) {
        UrlTicket box = alipayUrlTickets.remove(ticket);// 用 ticket 取真实地址
        if (box == null || box.getExpireAt().isBefore(LocalDateTime.now())) {
            return ResponseEntity.status(HttpStatus.GONE).build();
        }
        HttpHeaders headers = new HttpHeaders();
//        获取真实地址再来向浏览器请求
        headers.setLocation(URI.create(box.getUrl()));
        return new ResponseEntity<>(headers, HttpStatus.FOUND);
    }

    /**
     * 获取公网地址https://azxp.cc.cd
     *
     * @param request
     * @return
     */
    private String resolvePublicBaseUrl(HttpServletRequest request) {
        // 获取公网地址https://azxp.cc.cd
        String publicBase = alipayProperties.getPublicBaseUrl();

        if (StringUtils.hasText(publicBase)) {
//            返回配置地址
            return publicBase.trim().replaceAll("/+$", "") + request.getContextPath();
        }
        return request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort()
                + request.getContextPath();
    }

    @PostMapping("/mock")
    public R<?> mockPay(Authentication auth, @RequestBody PayBody b) {
        if (!mockPayEnabled) {
            throw new BusinessException("模拟支付未开启");
        }
        orderService.paySuccess(b.getOrderId(), uid(auth), true);
        return R.ok();
    }

    @GetMapping("/alipay/query")
    public R<Map<String, Object>> queryAlipayOrder(@RequestParam String orderNo) {
        Map<String, Object> result = new HashMap<>();
        result.put("orderNo", orderNo);
        result.put("alipayEnabled", alipayPayService.isEnabled());

        if (!alipayPayService.isEnabled()) {
            result.put("status", null);
            result.put("message", "支付宝未启用，请检查配置");
            return R.ok(result);
        }

        String status = alipayPayService.queryOrderStatus(orderNo);
        result.put("status", status);
        result.put("isPaid", "TRADE_SUCCESS".equals(status) || "TRADE_FINISHED".equals(status));

        if (status == null) {
            result.put("message", "查询失败或订单不存在");
        } else if ("TRADE_SUCCESS".equals(status)) {
            result.put("message", "支付成功");
        } else if ("TRADE_FINISHED".equals(status)) {
            result.put("message", "交易完成（不可退款）");
        } else if ("WAIT_BUYER_PAY".equals(status)) {
            result.put("message", "等待支付");
        } else if ("TRADE_CLOSED".equals(status)) {
            result.put("message", "交易已关闭");
        } else {
            result.put("message", "未知状态");
        }

        return R.ok(result);
    }


    /**
     * 支付宝异步通知，支付成功后回调
     *
     * @param request
     * @return
     */
    @PostMapping(value = "/alipay/notify", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<String> alipayNotify(HttpServletRequest request) {
        Map<String, String> params = new HashMap<>();
        request.getParameterMap().forEach((k, v) -> {
            if (v != null && v.length > 0)
                params.put(k, v[0]);
        });
        if (!alipayPayService.verifyNotify(params)) {
            return ResponseEntity.ok("failure");
        }
        //1、获取支付结果状态
        String status = params.get("trade_status");

        if (!"TRADE_SUCCESS".equals(status) && !"TRADE_FINISHED".equals(status)) {
            return ResponseEntity.ok("success");
        }
        try {
//         2、更新订单为已支付，进入抢单池   订单号   交易单号
            orderService.confirmPayFromAlipay(params.get("out_trade_no"), params.get("trade_no"));
        } catch (Exception e) {
            return ResponseEntity.ok("failure");
        }
        return ResponseEntity.ok("success");
    }

    @GetMapping(value = "/alipay/return", produces = "text/html;charset=UTF-8")
    public ResponseEntity<String> alipayReturn(HttpServletRequest request,
                                               @RequestParam(required = false) String out_trade_no,
                                               @RequestParam(required = false) String trade_no,
                                               @RequestParam(required = false) String trade_status,
                                               @RequestParam(required = false) String orderId,
                                               @RequestParam(required = false) String passback_params) {
        String displayOrderId = StringUtils.hasText(passback_params) ? passback_params : orderId;
        try {
            Map<String, String> params = new HashMap<>();
            request.getParameterMap().forEach((k, v) -> {
                if (v != null && v.length > 0)
                    params.put(k, v[0]);
            });
            params.remove("orderId");
            params.remove("passback_params");
            boolean ok = alipayPayService.verifyNotify(params);
            boolean successStatus = "TRADE_SUCCESS".equals(trade_status)
                    || "TRADE_FINISHED".equals(trade_status)
                    || (!StringUtils.hasText(trade_status)
                    && StringUtils.hasText(out_trade_no)
                    && StringUtils.hasText(trade_no));
            if (ok && successStatus && out_trade_no != null && trade_no != null) {
                orderService.confirmPayFromAlipay(out_trade_no, trade_no);
            }
        } catch (Exception ignore) {
        }
        String body = "<!doctype html><html><head><meta charset=\"UTF-8\"/>"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"/>"
                + "<title>支付结果</title></head><body style='font-family:-apple-system,BlinkMacSystemFont,\"Segoe UI\",sans-serif;"
                + "padding:20px;line-height:1.8;'>"
                + "<h3 style='margin:0 0 8px;'>支付已完成，请返回小程序查看订单状态</h3>"
                + "<p style='color:#666;margin:0;'>orderId="
                + safe(displayOrderId) + " / outTradeNo=" + safe(out_trade_no) + " / tradeNo=" + safe(trade_no) + "</p>"
                + "<p style='color:#999;'>若状态未刷新，可在订单详情页下拉刷新。</p>"
                + "</body></html>";
        return ResponseEntity.ok(body);
    }

    private static String safe(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @Data
    public static class PayBody {
        private Long orderId;
    }

    private static class UrlTicket {
        private final String url;
        private final LocalDateTime expireAt;

        private UrlTicket(String url, LocalDateTime expireAt) {
            this.url = url;
            this.expireAt = expireAt;
        }

        public String getUrl() {
            return url;
        }

        public LocalDateTime getExpireAt() {
            return expireAt;
        }
    }
}