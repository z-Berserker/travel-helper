package com.wenlv.ai.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wenlv.common.BusinessException;
import com.wenlv.config.LlmProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 【LLM接入-统一客户端】封装普通对话与流式对话。
 * 后续切换供应商（MaaS / DeepSeek / GLM）只需改本文件。
 * 默认按 OpenAI 兼容协议调用；如 MaaS 协议不一致，在此处增加适配分支。
 */
@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);

    private final LlmProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public LlmClient(LlmProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        log.info("LLM 配置状态：configured={}, model={}, baseUrl={}",
                properties.isConfigured(), properties.getModel(), properties.getBaseUrl());
    }

    public boolean isConfigured() {
        return properties.isConfigured();
    }

    public String model() {
        return properties.getModel();
    }

    public LlmResult chat(List<LlmMessage> messages) {
        ensureConfigured();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.getModel());
        body.put("messages", messages);
        body.put("stream", false);
        // 行程规划等长输出场景生成耗时波动大（实测 20~90 秒），超时类失败自动重试一次
        Exception lastError = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                return doChat(body);
            } catch (BusinessException e) {
                // 上游明确拒绝（HTTP 非 2xx）重试意义不大，直接抛出
                throw e;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new BusinessException(500, "AI 服务调用被中断");
            } catch (Exception e) {
                lastError = e;
                log.warn("LLM 调用第 {} 次尝试失败（{}），{}", attempt, e.getClass().getSimpleName(),
                        attempt < 2 ? "自动重试一次" : "已达最大重试次数");
            }
        }
        if (lastError instanceof java.net.http.HttpTimeoutException) {
            throw new BusinessException(500, "AI 生成超时（超过 " + properties.getTimeoutSeconds() + " 秒），请重试");
        }
        log.error("LLM 调用异常", lastError);
        throw new BusinessException(500, "AI 服务调用失败，请检查模型配置");
    }

    private LlmResult doChat(Map<String, Object> body) throws Exception {
        String json = objectMapper.writeValueAsString(body);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(resolveEndpoint()))
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Authorization", "Bearer " + properties.getApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = httpClient.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() / 100 != 2) {
            log.error("LLM 调用失败，HTTP {}，响应 {}", response.statusCode(), response.body());
            throw new BusinessException(500, "AI 服务调用失败：HTTP " + response.statusCode());
        }
        JsonNode root = objectMapper.readTree(response.body());
        String content = root.path("choices").path(0).path("message").path("content").asText("");
        int tokens = root.path("usage").path("total_tokens").asInt(0);
        return new LlmResult(content, tokens);
    }

    public void streamChat(List<LlmMessage> messages, Consumer<String> onChunk) {
        ensureConfigured();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.getModel());
        body.put("messages", messages);
        body.put("stream", true);
        try {
            String json = objectMapper.writeValueAsString(body);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(resolveEndpoint()))
                    .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                    .header("Content-Type", "application/json; charset=utf-8")
                    .header("Authorization", "Bearer " + properties.getApiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<InputStream> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() / 100 != 2) {
                throw new BusinessException(500, "AI 服务调用失败：HTTP " + response.statusCode());
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.startsWith("data:")) {
                        continue;
                    }
                    String data = line.substring(5).trim();
                    if (data.isEmpty() || "[DONE]".equals(data)) {
                        continue;
                    }
                    JsonNode node = objectMapper.readTree(data);
                    String delta = node.path("choices").path(0).path("delta").path("content").asText("");
                    if (!delta.isEmpty()) {
                        onChunk.accept(delta);
                    }
                }
            }
        } catch (BusinessException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(500, "AI 服务调用被中断");
        } catch (Exception e) {
            log.error("LLM 流式调用异常", e);
            throw new BusinessException(500, "AI 流式调用失败，请检查模型配置");
        }
    }

    private void ensureConfigured() {
        if (!properties.isConfigured()) {
            throw new BusinessException(1003,
                    "LLM 尚未配置：请在 application-local.yml 填写 llm.api-key 与 llm.base-url");
        }
    }

    private String resolveEndpoint() {
        String base = properties.getBaseUrl().trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (base.endsWith("/chat/completions")) {
            return base;
        }
        return base + "/chat/completions";
    }
}