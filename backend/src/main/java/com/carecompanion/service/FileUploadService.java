package com.carecompanion.service;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public interface FileUploadService {


    String store(MultipartFile file, String subDir) throws IOException;
}
