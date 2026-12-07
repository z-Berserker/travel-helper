package com.wenlv.storage;

import com.wenlv.common.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.PushbackInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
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

    /** 各允许类型的文件头（魔数），扩展名校验之外再加一层内容校验，防伪装上传 */
    private static final Map<String, List<Byte>> MAGIC_NUMBERS = Map.of(
            "jpg", List.of((byte) 0xFF, (byte) 0xD8, (byte) 0xFF),
            "jpeg", List.of((byte) 0xFF, (byte) 0xD8, (byte) 0xFF),
            "png", List.of((byte) 0x89, (byte) 0x50, (byte) 0x4E, (byte) 0x47),
            "gif", List.of((byte) 0x47, (byte) 0x49, (byte) 0x46, (byte) 0x38) // "GIF8"
    );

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
            try (InputStream raw = file.getInputStream();
                 PushbackInputStream input = new PushbackInputStream(raw, 16)) {
                if (!magicMatches(input, ext)) {
                    throw new BusinessException(400, "文件内容与扩展名不符，已拒绝保存");
                }
                Files.copy(input, targetDir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
            }
            return publicPrefix + "/" + dateDir + "/" + filename;
        } catch (IOException e) {
            throw new BusinessException(500, "文件保存失败");
        }
    }

    /** 校验流头部魔数是否匹配扩展名（webp 魔数在 offset 8 处，单独宽松处理）。校验后回推字节，保证写入文件完整。 */
    private boolean magicMatches(PushbackInputStream input, String ext) throws IOException {
        byte[] head = input.readNBytes(16);
        input.unread(head, 0, head.length);
        if (head.length < 4) return false;
        List<Byte> expected = MAGIC_NUMBERS.get(ext);
        if (expected == null) {
            // webp：RIFF....WEBP
            return head[0] == 'R' && head[1] == 'I' && head[2] == 'F' && head[3] == 'F'
                    && head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P';
        }
        for (int i = 0; i < expected.size(); i++) {
            if (head[i] != expected.get(i)) return false;
        }
        return true;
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