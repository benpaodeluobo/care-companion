package com.carecompanion.config;

import com.xxl.job.core.executor.impl.XxlJobSpringExecutor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(prefix = "carecompanion.xxl-job", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(XxlJobProperties.class)
public class XxlJobConfig {

    @Bean
    public XxlJobSpringExecutor xxlJobExecutor(XxlJobProperties p) {
        XxlJobSpringExecutor ex = new XxlJobSpringExecutor();
        ex.setAdminAddresses(p.getAdminAddresses());
        ex.setAppname(p.getAppname());
        ex.setAddress("");
        ex.setIp("");
        ex.setPort(p.getExecutorPort());
        ex.setAccessToken(p.getAccessToken());
        ex.setLogPath(p.getLogPath());
        ex.setLogRetentionDays(p.getLogRetentionDays());
        return ex;
    }
}
