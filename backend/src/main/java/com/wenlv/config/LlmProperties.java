package com.wenlv.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * 【LLM接入-配置属性】绑定 llm.api-key / llm.base-url / llm.model。
 * 三个值默认均为空，由用户在本地配置或云端 DEW 中填写。
 */
@ConfigurationProperties(prefix = "llm")
public class LlmProperties {

    private String apiKey = "";
    private String baseUrl = "";
    private String model = "deepseek-v4.1-flash-1017";
    // 行程规划等长输出场景生成耗时波动大（实测 20~90 秒），默认超时放宽到 180 秒
    private int timeoutSeconds = 180;

    /**
     * 是否已完成最小可用配置。
     */
    public boolean isConfigured() {
        return StringUtils.hasText(apiKey) && StringUtils.hasText(baseUrl);
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }
}