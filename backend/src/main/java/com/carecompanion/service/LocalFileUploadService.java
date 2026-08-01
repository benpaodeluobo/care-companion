package com.carecompanion.service;

import com.carecompanion.config.FileStorageProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "carecompanion.file-storage.type", havingValue = "local", matchIfMissing = true)
public class LocalFileUploadService implements FileUploadService {

    private final FileStorageProperties props;

    @Override
    public String store(MultipartFile file, String subDir) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("空文件");
        }
        String orig = file.getOriginalFilename();
        String ext = safeExt(orig);
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path base = Path.of(props.getLocalDir()).toAbsolutePath().normalize();
        Path target = base.resolve(subDir).resolve(name);
        Files.createDirectories(target.getParent());
        file.transferTo(target.toFile());
        return "/files/" + subDir + "/" + name;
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
