package com.carecompanion.service;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.ObjectMetadata;
import com.carecompanion.config.FileStorageProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.io.IOException;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "carecompanion.file-storage.type", havingValue = "oss")
public class AliyunOssFileUploadService implements FileUploadService {

    private final FileStorageProperties props;
    private OSS ossClient;

    @PostConstruct
    void init() {
        FileStorageProperties.Oss o = props.getOss();
        if (!StringUtils.hasText(o.getEndpoint()) || !StringUtils.hasText(o.getBucket())
                || !StringUtils.hasText(o.getAccessKeyId()) || !StringUtils.hasText(o.getAccessKeySecret())) {
            throw new IllegalStateException("file-storage.type=oss 时需配置 carecompanion.file-storage.oss.endpoint/bucket/access-key-id/access-key-secret");
        }
        String ep = normalizeEndpoint(o.getEndpoint());
        this.ossClient = new OSSClientBuilder().build(ep, o.getAccessKeyId(), o.getAccessKeySecret());
        log.info("Aliyun OSS client ready, bucket={} endpoint={}", o.getBucket(), ep);
    }

    @PreDestroy
    void shutdown() {
        if (ossClient != null) {
            ossClient.shutdown();
        }
    }


    @Override
    public String store(MultipartFile file, String subDir) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("空文件");
        }
        //读取阿里云配置
        FileStorageProperties.Oss o = props.getOss();
        String orig = file.getOriginalFilename(); // 原始文件名
        String ext = safeExt(orig);// 拿到后缀：jpg、png等
        String name = java.util.UUID.randomUUID().toString().replace("-", "") + "." + ext;
        //prefix=======care-companion/
        String prefix = o.getPrefix() == null ? "" : o.getPrefix().trim();

        if (!prefix.isEmpty() && !prefix.endsWith("/")) {
            prefix = prefix + "/";
        }
        //子目录名字
        String sub = subDir == null ? "" : subDir.replaceAll("^/+|/+$", "");
//        拼接最终上传路径String key = 前缀 + 子目录 + 文件名
        String key = prefix + (sub.isEmpty() ? name : sub + "/" + name);
//        设置阿里云上传元信息
        ObjectMetadata meta = new ObjectMetadata();
        meta.setContentLength(file.getSize());
        if (StringUtils.hasText(file.getContentType())) {
            meta.setContentType(file.getContentType());
        }
//        上传  ossClient.putObject("peishenbang", "care-companion/admin-avatar/c95d38c412d34d8796be66ee698932cc.png", inputStream, meta);
        ossClient.putObject(o.getBucket(), key, file.getInputStream(), meta);
        return publicUrl(key);
    }

    // key = "care-companion/admin-avatar/c95d38c412d34d8796be66ee698932cc.png"
// publicBaseUrl = "https://peishenbang.oss-cn-beijing.aliyuncs.com"
    private String publicUrl(String key) {
        FileStorageProperties.Oss o = props.getOss();
        //
        if (StringUtils.hasText(o.getPublicBaseUrl())) {
            String base = o.getPublicBaseUrl().trim();
            if (!base.endsWith("/")) {
                base = base + "/";
            }
//        https://peishenbang.oss-cn-beijing.aliyuncs.com/care-companion/admin-avatar/9409ae7908c94f3c81b75ba9b7ac72d0.png
            return base + key;
        }
        String ep = o.getEndpoint().replace("https://", "").replace("http://", "").trim();
//        https://peishenbang.oss-cn-beijing.aliyuncs.com/care-companion/admin-avatar/9409ae7908c94f3c81b75ba9b7ac72d0.png
        return "https://" + o.getBucket() + "." + ep + "/" + key;
    }

    private static String normalizeEndpoint(String endpoint) {
        String e = endpoint.trim();
        if (!e.startsWith("http://") && !e.startsWith("https://")) {
            return "https://" + e;
        }
        return e;
    }

    private static String safeExt(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "bin";
        }
        String e = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        e = e.replaceAll("[^a-z0-9]", "");
        if (e.isEmpty() || e.length() > 8) {
            return "bin";
        }
        if (!e.matches("jpg|jpeg|png|gif|webp|pdf|mp4|mov|webm|m4v")) {
            return "bin";
        }
        return e;
    }
}
