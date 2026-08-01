package com.carecompanion.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class ProviderAutoGrabRedisService {

    private final StringRedisTemplate redis;

    private static final String KEY_PREFIX = "provider:auto_grab:";
    private static final long DEFAULT_TTL_DAYS = 365;

    /**
     * 切换自动接单
     *
     * @param providerId
     * @param enabled
     */
    public void setAutoGrab(Long providerId, boolean enabled) {
        String key = KEY_PREFIX + providerId;//provider:auto_grab:
        redis.opsForValue().set(key, enabled ? "1" : "0", DEFAULT_TTL_DAYS, TimeUnit.DAYS);
    }

    /**
     * 是否自动接单 null:自动接单 1:自动接单 0:关闭
     *
     * @param providerId
     * @return 是否自动接单
     */
    public boolean isAutoGrabEnabled(Long providerId) {
        String key = KEY_PREFIX + providerId;
        String val = redis.opsForValue().get(key);
        return val == null || "1".equals(val);
    }
}