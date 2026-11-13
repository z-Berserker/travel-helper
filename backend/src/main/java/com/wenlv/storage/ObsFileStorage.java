package com.wenlv.storage;

import com.obs.services.ObsClient;
import com.obs.services.exception.ObsException;
import com.obs.services.model.HttpMethodEnum;
import com.obs.services.model.ObjectMetadata;
import com.obs.services.model.TemporarySignatureRequest;
import com.obs.services.model.TemporarySignatureResponse;
import com.wenlv.common.BusinessException;
import com.wenlv.config.ObsProperties;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;

/**
 * 【华为云接入-OBS实现】cloud 或 obs profile 生效。
 * 通过华为云 OBS Java SDK 完成上传、删除，并返回可访问 URL。
 * 配置项：obs.endpoint / obs.ak / obs.sk / obs.bucket / obs.public-url。
 */
@Service
@Profile({"cloud", "obs"})
public class ObsFileStorage implements FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(ObsFileStorage.class);
    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "webp", "gif");

    private final ObsProperties properties;
    private volatile ObsClient obsClient;

    public ObsFileStorage(ObsProperties properties) {
        this.properties = properties;
        log.info("OBS 配置状态：configured={}, endpoint={}, bucket={}",
                properties.isConfigured(), properties.getEndpoint(), properties.getBucket());
    }

    @Override
    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "上传文件不能为空");
        }
        String original = StringUtils.cleanPath(
                file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
        String ext = StringUtils.getFilenameExtension(original);
        ext = ext == null ? "" : ext.toLowerCase();
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BusinessException(400, "仅支持 jpg/jpeg/png/webp/gif 图片");
        }

        String dateDir = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String objectKey = "wenlv/" + dateDir + "/" + UUID.randomUUID().toString().replace("-", "") + "." + ext;

        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentType(file.getContentType());
        metadata.setContentLength(file.getSize());

        try (InputStream input = file.getInputStream()) {
            client().putObject(properties.getBucket(), objectKey, input, metadata);
        } catch (IOException e) {
            throw new BusinessException(500, "读取上传文件失败");
        } catch (ObsException e) {
            log.error("OBS 上传失败，status={}", e.getResponseCode(), e);
            throw new BusinessException(500, "OBS 上传失败：" + e.getErrorMessage());
        }
        return buildUrl(objectKey);
    }

    @Override
    public void delete(String url) {
        String objectKey = extractObjectKey(url);
        if (!StringUtils.hasText(objectKey)) {
            return;
        }
        try {
            client().deleteObject(properties.getBucket(), objectKey);
        } catch (Exception e) {
            log.warn("OBS 删除失败，key={}", objectKey, e);
        }
    }

    @Override
    public String signedUrl(String url) {
        if (!isOwnUrl(url)) {
            return url;
        }
        String objectKey = extractObjectKey(url);
        if (!StringUtils.hasText(objectKey)) {
            return url;
        }
        try {
            TemporarySignatureRequest request = new TemporarySignatureRequest(HttpMethodEnum.GET, 3600);
            request.setBucketName(properties.getBucket());
            request.setObjectKey(objectKey);
            TemporarySignatureResponse response = client().createTemporarySignature(request);
            return response.getSignedUrl();
        } catch (Exception e) {
            log.warn("OBS 签名 URL 生成失败，key={}", objectKey, e);
            return url;
        }
    }

    private boolean isOwnUrl(String url) {
        if (!StringUtils.hasText(url)) {
            return false;
        }
        try {
            if (StringUtils.hasText(properties.getPublicUrl())) {
                return url.startsWith(trimTrailingSlash(properties.getPublicUrl()) + "/");
            }
            String endpointHost = URI.create(normalizeEndpoint(properties.getEndpoint())).getHost();
            String urlHost = URI.create(url).getHost();
            return urlHost != null && urlHost.equals(properties.getBucket() + "." + endpointHost);
        } catch (IllegalArgumentException e) {
            return false;
        }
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

    private ObsClient client() {
        if (!properties.isConfigured()) {
            throw new BusinessException(1003,
                    "OBS 尚未配置，请填写 obs.endpoint / obs.ak / obs.sk / obs.bucket");
        }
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

    private String buildUrl(String objectKey) {
        if (StringUtils.hasText(properties.getPublicUrl())) {
            return trimTrailingSlash(properties.getPublicUrl()) + "/" + objectKey;
        }
        String endpoint = normalizeEndpoint(properties.getEndpoint());
        String host = URI.create(endpoint).getHost();
        return "https://" + properties.getBucket() + "." + host + "/" + objectKey;
    }

    private String extractObjectKey(String url) {
        if (!StringUtils.hasText(url)) {
            return null;
        }
        if (StringUtils.hasText(properties.getPublicUrl())) {
            String prefix = trimTrailingSlash(properties.getPublicUrl()) + "/";
            if (url.startsWith(prefix)) {
                return url.substring(prefix.length());
            }
        }
        try {
            String path = URI.create(url).getPath();
            if (path == null) {
                return null;
            }
            if (path.startsWith("/")) {
                path = path.substring(1);
            }
            String bucketPrefix = properties.getBucket() + "/";
            if (path.startsWith(bucketPrefix)) {
                path = path.substring(bucketPrefix.length());
            }
            return path;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String normalizeEndpoint(String endpoint) {
        String value = endpoint.trim();
        if (!value.startsWith("http://") && !value.startsWith("https://")) {
            value = "https://" + value;
        }
        return trimTrailingSlash(value);
    }

    private String trimTrailingSlash(String value) {
        String result = value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}