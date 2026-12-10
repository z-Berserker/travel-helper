package com.wenlv.amap.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wenlv.common.BusinessException;
import com.wenlv.config.AmapProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 【高德地图接入-统一客户端】封装 Web 服务 POI 文本搜索，用于酒店数据抓取兜底。
 * 端点固定为 restapi.amap.com，key 来自 AmapProperties。
 */
@Component
public class AmapClient {

    private static final Logger log = LoggerFactory.getLogger(AmapClient.class);
    private static final String BASE_URL = "https://restapi.amap.com";

    private final AmapProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public AmapClient(AmapProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        log.info("高德地图配置状态：configured={}", properties.isConfigured());
    }

    public boolean isConfigured() {
        return properties.isConfigured();
    }

    /**
     * 高德 POI 文本搜索酒店。用于数据库无数据时抓取兜底。
     *
     * @param city    城市（可空）
     * @param keyword 关键词（可空）
     * @param offset  每页条数（最大 50）
     * @param page    页码
     */
    public List<AmapHotel> searchHotels(String city, String keyword, int offset, int page) {
        ensureConfigured();
        StringBuilder query = new StringBuilder();
        query.append("key=").append(encode(properties.getKey()));
        query.append("&offset=").append(Math.min(Math.max(offset, 1), 50));
        query.append("&page=").append(Math.max(page, 1));
        if (StringUtils.hasText(keyword)) {
            query.append("&keywords=").append(encode(keyword));
        }
        if (StringUtils.hasText(city)) {
            query.append("&city=").append(encode(city));
        }
        query.append("&extensions=base");

        String url = BASE_URL + "/v3/place/text?" + query;
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() / 100 != 2) {
                throw new BusinessException(500, "高德地图调用失败：HTTP " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            if (!"1".equals(root.path("status").asText(""))) {
                throw new BusinessException(500,
                        "高德地图接口返回异常：" + root.path("info").asText(""));
            }
            List<AmapHotel> result = new ArrayList<>();
            for (JsonNode poi : root.path("pois")) {
                result.add(parseHotel(poi));
            }
            return result;
        } catch (BusinessException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(500, "高德地图调用被中断");
        } catch (Exception e) {
            log.error("高德地图搜索异常", e);
            throw new BusinessException(500, "高德地图调用失败");
        }
    }

    /**
     * 高德天气查询（天气预报，含未来几天）。city 传行政区划编码 adcode。
     * 端点：/v3/weather/weatherInfo?city=adcode&extensions=all
     */
    public JsonNode weatherForecast(String adcode) {
        ensureConfigured();
        String url = BASE_URL + "/v3/weather/weatherInfo?key=" + encode(properties.getKey())
                + "&city=" + encode(adcode) + "&extensions=all";
        return getJson(url, "高德天气查询");
    }

    /**
     * 地理编码：城市名 → 行政区划编码 adcode（取第一个结果的 adcode）。
     * 端点：/v3/geocode/geo?address=城市名
     */
    public String adcodeOf(String city) {
        ensureConfigured();
        String url = BASE_URL + "/v3/geocode/geo?key=" + encode(properties.getKey())
                + "&address=" + encode(city);
        JsonNode root = getJson(url, "高德地理编码");
        return root.path("geocodes").path(0).path("adcode").asText("");
    }

    /**
     * 高德 IP 定位：定位到城市级坐标（浏览器原生定位不可用时的兜底）。
     * 端点：/v3/ip?key=...&ip=...；ip 传空时按请求来源 IP 定位。
     * 返回 rectangle 为"左下角经纬度|右上角经纬度"，由调用方取中心点。
     */
    public JsonNode ipLocation(String ip) {
        ensureConfigured();
        StringBuilder url = new StringBuilder(BASE_URL + "/v3/ip?key=" + encode(properties.getKey()));
        if (StringUtils.hasText(ip)) {
            url.append("&ip=").append(encode(ip));
        }
        return getJson(url.toString(), "高德IP定位");
    }

    /** 统一的 GET 请求 + 错误处理 */
    private JsonNode getJson(String url, String actionName) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() / 100 != 2) {
                throw new BusinessException(500, actionName + "失败：HTTP " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            if (!"1".equals(root.path("status").asText(""))) {
                throw new BusinessException(500,
                        actionName + "接口返回异常：" + root.path("info").asText(""));
            }
            return root;
        } catch (BusinessException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(500, actionName + "被中断");
        } catch (Exception e) {
            log.error(actionName + "异常", e);
            throw new BusinessException(500, actionName + "失败");
        }
    }

    private AmapHotel parseHotel(JsonNode poi) {
        String rating = "";
        JsonNode bizExt = poi.path("biz_ext");
        if (bizExt != null && bizExt.has("rating")) {
            rating = bizExt.path("rating").asText("");
        }
        String photoUrl = "";
        JsonNode photos = poi.path("photos");
        if (photos != null && photos.isArray() && photos.size() > 0) {
            photoUrl = photos.get(0).path("url").asText("");
        }
        return new AmapHotel(
                poi.path("id").asText(""),
                poi.path("name").asText(""),
                poi.path("address").asText(""),
                poi.path("cityname").asText(""),
                poi.path("adname").asText(""),
                poi.path("location").asText(""),
                poi.path("tel").asText(""),
                rating,
                poi.path("type").asText(""),
                photoUrl
        );
    }

    private void ensureConfigured() {
        if (!properties.isConfigured()) {
            throw new BusinessException(1003,
                    "地图服务暂未启用：需要配置高德服务 Key 后才能使用地图相关功能");
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}