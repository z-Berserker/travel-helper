package com.wenlv.storage;

import org.springframework.web.multipart.MultipartFile;

/**
 * 【华为云接入-对象存储接口】统一上传、删除、获取 URL。
 */
public interface FileStorageService {

    /**
     * 保存文件并返回可访问 URL。
     */
    String store(MultipartFile file);

    /**
     * 按 URL 删除文件。
     */
    void delete(String url);

    /**
     * 生成可临时访问的签名 URL；本地存储直接返回原 URL。
     */
    String signedUrl(String url);
}