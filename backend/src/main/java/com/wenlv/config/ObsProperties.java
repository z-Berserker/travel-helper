package com.wenlv.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 【华为云接入-对象存储配置】OBS 配置项，全部为占位符。
 */
@ConfigurationProperties(prefix = "obs")
public class ObsProperties {

    private String endpoint = "";
    private String ak = "";
    private String sk = "";
    private String bucket = "";
    private String publicUrl = "";

    public boolean isConfigured() {
        return !endpoint.isBlank() && !ak.isBlank() && !sk.isBlank() && !bucket.isBlank();
    }

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getAk() {
        return ak;
    }

    public void setAk(String ak) {
        this.ak = ak;
    }

    public String getSk() {
        return sk;
    }

    public void setSk(String sk) {
        this.sk = sk;
    }

    public String getBucket() {
        return bucket;
    }

    public void setBucket(String bucket) {
        this.bucket = bucket;
    }

    public String getPublicUrl() {
        return publicUrl;
    }

    public void setPublicUrl(String publicUrl) {
        this.publicUrl = publicUrl;
    }
}