package com.wenlv;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * 文旅全栈系统 Demo 启动类。
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class WenlvApplication {

    public static void main(String[] args) {
        SpringApplication.run(WenlvApplication.class, args);
    }
}