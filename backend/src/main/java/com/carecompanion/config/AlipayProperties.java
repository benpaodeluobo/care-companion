package com.carecompanion.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Data
@Component
@ConfigurationProperties(prefix = "carecompanion.alipay")
public class AlipayProperties implements EnvironmentAware {
    private boolean enabled;
    private String appId;
    private String privateKey;
    private String alipayPublicKey;
    private String sellerId;
    /**
     * 异步通知完整 URL（须公网可达；与 {@link #publicBaseUrl} 二选一或同时配置时优先本项）。
     */
    private String notifyUrl;
    /**
     * 公网根地址（无尾斜杠），如 ngrok：https://xxx.ngrok-free.app。
     * 未配置 {@link #notifyUrl} 时，自动拼接为：{@code {publicBaseUrl}/api/client/pay/alipay/notify}（与 server.servlet.context-path=/api 一致）。
     */
    private String publicBaseUrl;
    /** 支付完成同步跳转（用户浏览器），可带业务路径如 H5 订单页 */
    private String returnUrl;
    /**
     * 支付宝网关。沙箱常见：{@code https://openapi-sandbox.dl.alipaydev.com/gateway.do} 或 {@code https://openapi.alipaydev.com/gateway.do}；
     * 生产：{@code https://openapi.alipay.com/gateway.do}
     */
    private String serverUrl = "https://openapi-sandbox.dl.alipaydev.com/gateway.do";

    /**
     * 仅当 profile 含 local 时生效：未配置 notify-url / public-base-url 时，使用本机地址占位，
     * 便于填好沙箱密钥后即可调用下单接口（支付宝服务器无法访问 127.0.0.1，异步通知需再配 ngrok 或完整 notify-url）。
     */
    private boolean devFallbackLocalNotify = true;

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    /**
     * 最终异步通知地址/api/client/pay/alipay/notify
     */
    public String resolveNotifyUrl() {
        if (StringUtils.hasText(notifyUrl)) {
            return notifyUrl.trim();
        }
    //设置异步通知地址/api/client/pay/alipay/notify"
        if (StringUtils.hasText(publicBaseUrl)) {
            String base = publicBaseUrl.trim().replaceAll("/+$", "");
            return base + "/api/client/pay/alipay/notify";
        }
        if (devFallbackLocalNotify && environment != null && environment.acceptsProfiles(Profiles.of("local"))) {
            String port = environment.getProperty("server.port", "8080");
            return "http://127.0.0.1:" + port + "/api/client/pay/alipay/notify";
        }
        return "";
    }

    /**
     * 最终同步回跳地址：显式 return-url 优先，否则走 public-base-url 或 local 回落地址。
     * 回跳统一落到后端页面，避免第三方页面在小程序 WebView 中出现格式异常。
     */
    public String resolveReturnUrl() {
        if (StringUtils.hasText(returnUrl)) {
            return returnUrl.trim();
        }
        if (StringUtils.hasText(publicBaseUrl)) {
            String base = publicBaseUrl.trim().replaceAll("/+$", "");
            return base + "/api/client/pay/alipay/return";
        }
        if (devFallbackLocalNotify && environment != null && environment.acceptsProfiles(Profiles.of("local"))) {
            String port = environment.getProperty("server.port", "8080");
            return "http://127.0.0.1:" + port + "/api/client/pay/alipay/return";
        }
        return "";
    }

    /** 环境变量中的 PEM 常带字面量 \n，与 SDK 对齐 */
    public String normalizedPrivateKey() {
        return normalizePemLinebreaks(privateKey);
    }

    public String normalizedAlipayPublicKey() {
        return normalizePemLinebreaks(alipayPublicKey);
    }

    /**
     * 运行时网关兜底：若配置为 openapi.alipaydev.com 且当前环境访问受限，自动切到 dl 域名。
     */
    public String resolveServerUrl() {
        String raw = StringUtils.hasText(serverUrl)
                ? serverUrl.trim()
                : "https://openapi-sandbox.dl.alipaydev.com/gateway.do";
        return raw.replace("https://openapi.alipaydev.com/gateway.do",
                "https://openapi-sandbox.dl.alipaydev.com/gateway.do");
    }

    private static String normalizePemLinebreaks(String key) {
        if (!StringUtils.hasText(key)) {
            return "";
        }
        String k = key.trim();
        if (k.contains("\\n")) {
            k = k.replace("\\n", "\n");
        }
        return k;
    }
}
