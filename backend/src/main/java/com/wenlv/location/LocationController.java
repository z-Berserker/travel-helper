package com.wenlv.location;

import com.fasterxml.jackson.databind.JsonNode;
import com.wenlv.amap.client.AmapClient;
import com.wenlv.common.BusinessException;
import com.wenlv.common.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 【IP 定位兜底】浏览器原生定位（geolocation）不可用时的降级定位：
 * 桌面浏览器定位走 Google 服务（境内网络常超时）、非 HTTPS 环境直接禁用，
 * 此接口经后端调高德 /v3/ip 定位到城市级坐标（精度约城市级别，足够触发"附近景区"演示）。
 * 内网/回环 IP 不传 ip 参数（高德按请求来源定位）；高德无法定位时返回友好错误，
 * 前端降级提示使用"模拟位置"（著名景点下拉）。
 */
@RestController
@RequestMapping("/api/v1/location")
public class LocationController {

    private final AmapClient amapClient;

    public LocationController(AmapClient amapClient) {
        this.amapClient = amapClient;
    }

    @GetMapping("/ip")
    public Result<Map<String, Object>> ipLocate(HttpServletRequest request) {
        String ip = clientIp(request);
        // 仅公网客户端 IP 才显式传参；内网/回环走"请求来源定位"（服务器出口与用户同城）
        JsonNode root = amapClient.ipLocation(isPublicIp(ip) ? ip : "");

        // rectangle 实测格式："113.10,22.93;113.67,23.38"（左下;右上，分号分隔；兼容竖线）
        String rectangle = root.path("rectangle").asText("");
        String[] corners = rectangle.split("[;|]");
        if (corners.length < 2 || !corners[0].contains(",") || !corners[1].contains(",")) {
            throw new BusinessException(1004, "IP 定位不可用，请使用著名景点模拟位置演示");
        }
        String[] sw = corners[0].split(",");
        String[] ne = corners[1].split(",");
        double latitude = (Double.parseDouble(sw[1]) + Double.parseDouble(ne[1])) / 2;
        double longitude = (Double.parseDouble(sw[0]) + Double.parseDouble(ne[0])) / 2;

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("city", root.path("city").asText(""));
        data.put("adcode", root.path("adcode").asText(""));
        data.put("latitude", latitude);
        data.put("longitude", longitude);
        return Result.ok(data);
    }

    /** 取真实客户端 IP：X-Forwarded-For 第一跳优先（nginx 反代场景） */
    private String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(xff)) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    /** 是否公网 IP：回环 / 10.x / 192.168.x / 172.16-31.x / 链路本地 视为内网 */
    private boolean isPublicIp(String ip) {
        if (!StringUtils.hasText(ip)) {
            return false;
        }
        if ("127.0.0.1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip) || "localhost".equalsIgnoreCase(ip)) {
            return false;
        }
        if (ip.startsWith("10.") || ip.startsWith("192.168.") || ip.startsWith("169.254.")) {
            return false;
        }
        if (ip.matches("^172\\.(1[6-9]|2\\d|3[01])\\..*")) {
            return false;
        }
        return ip.contains(".");
    }
}
