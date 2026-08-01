package com.carecompanion.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "carecompanion.file-storage")
public class FileStorageProperties {
    /** oss：阿里云 OSS */
    private String type = "local";
    private String localDir = "./data/uploads";
    private Oss oss = new Oss();

    @Data
    public static class Oss {
        private String endpoint;
        private String bucket;
        private String accessKeyId;
        private String accessKeySecret;
        // 对象键前缀
        private String prefix = "";

        private String publicBaseUrl;
    }
}
