package com.carecompanion.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "carecompanion.xxl-job")
public class XxlJobProperties {
    private boolean enabled = false;
    private String adminAddresses = "http://127.0.0.1:8088/xxl-job-admin";
    private String accessToken = "default_token";
    private String appname = "care-companion-executor";
    private int executorPort = 9999;
    private String logPath = "./logs/xxl-job";
    private int logRetentionDays = 7;
}
