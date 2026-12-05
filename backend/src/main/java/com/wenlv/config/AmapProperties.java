package com.wenlv.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * 【高德地图接入-配置属性】绑定 amap.key。
 * 用于酒店数据抓取（POI 搜索兜底）。
 */
@ConfigurationProperties(prefix = "amap")
public class AmapProperties {

    private String key = "";

    /**
     * 是否已完成最小可用配置。
     */
    public boolean isConfigured() {
        return StringUtils.hasText(key);
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }
}