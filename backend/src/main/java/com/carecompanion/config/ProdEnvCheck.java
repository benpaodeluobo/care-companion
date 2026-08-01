package com.carecompanion.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 生产环境启动时检查 JWT 等关键配置，避免误用开发默认值。
 */
@Slf4j
@Component
@Profile("prod")
public class ProdEnvCheck implements ApplicationRunner {

    @Value("${carecompanion.jwt.secret}")
    private String jwtSecret;

    @Override
    public void run(ApplicationArguments args) {
        if (jwtSecret == null || jwtSecret.length() < 32) {
            log.error("【生产】JWT_SECRET 长度应不少于 32 字符，请通过环境变量注入");
        }
        if (jwtSecret != null && jwtSecret.contains("care-companion-jwt-secret-key-min-32")) {
            log.error("【生产】检测到开发用 JWT 密钥，请务必更换 JWT_SECRET");
        }
        log.info("陪诊帮 API 已启动 (profile=prod)");
    }
}
