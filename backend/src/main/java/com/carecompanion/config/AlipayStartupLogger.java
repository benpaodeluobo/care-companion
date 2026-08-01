package com.carecompanion.config;

import com.carecompanion.service.AlipayPayService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AlipayStartupLogger {

    private final AlipayPayService alipayPayService;
    private final AlipayProperties alipayProperties;

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (!alipayPayService.isEnabled()) {
            log.info("[支付宝] 未就绪：alipayEnabled=false（需 ALIPAY_ENABLED=true + 沙箱密钥）");
            return;
        }
        log.info("[支付宝] 已就绪 gateway={} notifyUrl={} returnUrl={}",
                alipayProperties.resolveServerUrl(),
                alipayProperties.resolveNotifyUrl(),
                alipayProperties.resolveReturnUrl());
    }
}