package com.wenlv.module.file.controller;

import com.wenlv.common.Result;
import com.wenlv.storage.FileStorageService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 文件上传接口：local 走本地存储，cloud 走 OBS。
 */
@RestController
@RequestMapping("/api/v1/files")
public class FileController {

    private final FileStorageService fileStorageService;

    public FileController(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @PostMapping("/upload")
    public Result<Map<String, String>> upload(@RequestParam("file") MultipartFile file) {
        String url = fileStorageService.store(file);
        return Result.ok(Map.of("url", url));
    }

    @DeleteMapping
    public Result<Void> delete(@RequestParam String url) {
        fileStorageService.delete(url);
        return Result.ok();
    }

    @GetMapping("/signed")
    public Result<Map<String, String>> signed(@RequestParam String url) {
        return Result.ok(Map.of("url", url, "signedUrl", fileStorageService.signedUrl(url)));
    }
}