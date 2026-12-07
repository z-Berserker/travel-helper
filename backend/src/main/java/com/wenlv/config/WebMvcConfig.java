package com.wenlv.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * 静态资源映射：把本地上传目录映射到 /uploads/**。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Value("${storage.local-path:.data/uploads}")
    private String localPath;

    @Value("${storage.public-prefix:/uploads}")
    private String publicPrefix;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = Paths.get(localPath).toAbsolutePath().normalize().toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler(publicPrefix + "/**").addResourceLocations(location);
    }
}