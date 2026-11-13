package com.wenlv.storage;

import com.wenlv.common.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;

/**
 * 【华为云接入-本地存储实现】local profile 把文件存到 .data/uploads。
 * 启用 obs profile 时自动让位给 OBS 实现。
 */
@Service
@Profile("local & !obs")
public class LocalFileStorage implements FileStorageService {

    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "webp", "gif");

    @Value("${storage.local-path:.data/uploads}")
    private String localPath;

    @Value("${storage.public-prefix:/uploads}")
    private String publicPrefix;

    @Override
    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "上传文件不能为空");
        }
        String original = StringUtils.cleanPath(file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
        String ext = StringUtils.getFilenameExtension(original);
        ext = ext == null ? "" : ext.toLowerCase();
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BusinessException(400, "仅支持 jpg/jpeg/png/webp/gif 图片");
        }
        String dateDir = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            Path root = Paths.get(localPath).toAbsolutePath().normalize();
            Path targetDir = root.resolve(dateDir);
            Files.createDirectories(targetDir);
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, targetDir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
            }
            return publicPrefix + "/" + dateDir + "/" + filename;
        } catch (IOException e) {
            throw new BusinessException(500, "文件保存失败");
        }
    }

    @Override
    public void delete(String url) {
        if (url == null || !url.startsWith(publicPrefix + "/")) {
            return;
        }
        String relative = url.substring(publicPrefix.length() + 1);
        try {
            Path root = Paths.get(localPath).toAbsolutePath().normalize();
            Path target = root.resolve(relative).normalize();
            if (target.startsWith(root)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException ignored) {
            // 删除失败不阻断业务
        }
    }

    @Override
    public String signedUrl(String url) {
        return url;
    }
}