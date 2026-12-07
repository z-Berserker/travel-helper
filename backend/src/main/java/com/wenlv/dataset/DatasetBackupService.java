package com.wenlv.dataset;

import com.obs.services.ObsClient;
import com.obs.services.model.ObjectMetadata;
import com.wenlv.common.BusinessException;
import com.wenlv.config.ObsProperties;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 数据集备份服务：把项目 dataset/ 目录上传到 OBS。
 * 仅在 cloud / obs profile 生效，且接口仅 ADMIN 可调用。
 */
@Service
@Profile({"cloud", "obs"})
public class DatasetBackupService {

    private static final Logger log = LoggerFactory.getLogger(DatasetBackupService.class);
    private static final Pattern DATE_PATTERN = Pattern.compile("\\d{8}");

    private final ObsProperties properties;

    @Value("${dataset.local-path:../dataset}")
    private String localPath;

    @Value("${dataset.obs-prefix:dataset}")
    private String obsPrefix;

    private volatile ObsClient obsClient;

    public DatasetBackupService(ObsProperties properties) {
        this.properties = properties;
    }

    public Map<String, Object> backup(String date) {
        if (!properties.isConfigured()) {
            throw new BusinessException(1003, "OBS 尚未配置，请检查 scripts/.env.cloud.local");
        }
        String day = normalizeDate(date);
        Path datasetDir = resolveDatasetRoot().resolve("china-5a");
        if (!Files.isDirectory(datasetDir)) {
            throw new BusinessException(404, "未找到 dataset/china-5a 目录");
        }

        List<String> keys = new ArrayList<>();
        List<Path> files;
        try (Stream<Path> stream = Files.walk(datasetDir)) {
            files = stream.filter(Files::isRegularFile).sorted().collect(Collectors.toList());
        } catch (IOException e) {
            throw new BusinessException(500, "遍历数据集目录失败");
        }

        for (Path file : files) {
            String relative = datasetDir.relativize(file).toString().replace('\\', '/');
            String key = obsPrefix + "/china-5a/" + day + "/" + relative;
            upload(file, key);
            if (!client().doesObjectExist(properties.getBucket(), key)) {
                throw new BusinessException(500, "OBS 对象校验失败：" + key);
            }
            keys.add(key);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("bucket", properties.getBucket());
        result.put("date", day);
        result.put("count", keys.size());
        result.put("keys", keys);
        log.info("数据集备份完成，bucket={}, date={}, files={}", properties.getBucket(), day, keys.size());
        return result;
    }

    private void upload(Path file, String key) {
        try (InputStream input = Files.newInputStream(file)) {
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(Files.size(file));
            metadata.setContentType(contentType(file));
            client().putObject(properties.getBucket(), key, input, metadata);
        } catch (IOException e) {
            throw new BusinessException(500, "读取数据集文件失败：" + file.getFileName());
        }
    }

    private String contentType(Path file) {
        String name = file.getFileName().toString().toLowerCase();
        if (name.endsWith(".csv")) {
            return "text/csv; charset=utf-8";
        }
        if (name.endsWith(".json")) {
            return "application/json; charset=utf-8";
        }
        if (name.endsWith(".md")) {
            return "text/markdown; charset=utf-8";
        }
        if (name.endsWith(".txt")) {
            return "text/plain; charset=utf-8";
        }
        return "application/octet-stream";
    }

    private String normalizeDate(String date) {
        if (date == null || date.isBlank()) {
            return LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        }
        String value = date.trim();
        if (!DATE_PATTERN.matcher(value).matches()) {
            throw new BusinessException(400, "date 必须为 yyyyMMdd 格式");
        }
        return value;
    }

    private Path resolveDatasetRoot() {
        Path configured = Paths.get(localPath).toAbsolutePath().normalize();
        if (Files.isDirectory(configured)) {
            return configured;
        }
        Path fallback = Paths.get("dataset").toAbsolutePath().normalize();
        if (Files.isDirectory(fallback)) {
            return fallback;
        }
        Path parent = Paths.get("..", "dataset").toAbsolutePath().normalize();
        if (Files.isDirectory(parent)) {
            return parent;
        }
        throw new BusinessException(404, "未找到 dataset 目录");
    }

    private ObsClient client() {
        ObsClient local = obsClient;
        if (local == null) {
            synchronized (this) {
                if (obsClient == null) {
                    obsClient = new ObsClient(
                            properties.getAk(),
                            properties.getSk(),
                            normalizeEndpoint(properties.getEndpoint()));
                }
                local = obsClient;
            }
        }
        return local;
    }

    private String normalizeEndpoint(String endpoint) {
        String value = endpoint.trim();
        if (!value.startsWith("http://") && !value.startsWith("https://")) {
            value = "https://" + value;
        }
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }

    @PreDestroy
    public void close() {
        if (obsClient != null) {
            try {
                obsClient.close();
            } catch (IOException e) {
                log.warn("关闭 OBS 客户端失败", e);
            }
        }
    }
}