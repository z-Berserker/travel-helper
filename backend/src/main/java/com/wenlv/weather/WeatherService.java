package com.wenlv.weather;

import com.fasterxml.jackson.databind.JsonNode;
import com.wenlv.amap.client.AmapClient;
import com.wenlv.cache.CacheService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 【高德地图接入-天气服务】城市名 → adcode → 天气预报。
 * 结果缓存 1 小时（高德天气每天 3~4 次更新），adcode 映射缓存 24 小时。
 */
@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    private final AmapClient amapClient;
    private final CacheService cacheService;

    public WeatherService(AmapClient amapClient, CacheService cacheService) {
        this.amapClient = amapClient;
        this.cacheService = cacheService;
    }

    /**
     * 查询城市天气预报。
     *
     * @return {city, adcode, reportTime, forecasts:[{date, week, dayweather, nightweather, daytemp, nighttemp}...]}
     */
    public Map<String, Object> forecast(String city) {
        if (!StringUtils.hasText(city)) {
            throw new com.wenlv.common.BusinessException(400, "请提供城市名称");
        }
        String cacheKey = "weather:forecast:" + city.trim();
        String cached = cacheService.get(cacheKey);
        if (StringUtils.hasText(cached)) {
            try {
                return new com.fasterxml.jackson.databind.ObjectMapper().readValue(cached, Map.class);
            } catch (Exception ignored) {
                // 缓存损坏则重新拉取
            }
        }
        if (!amapClient.isConfigured()) {
            throw new com.wenlv.common.BusinessException(1003,
                    "高德地图尚未配置：请在 application-local.yml 填写 amap.key");
        }
        String adcode = resolveAdcode(city.trim());
        if (!StringUtils.hasText(adcode)) {
            throw new com.wenlv.common.BusinessException(404, "未找到城市「" + city + "」的行政区划编码");
        }
        JsonNode root = amapClient.weatherForecast(adcode);
        JsonNode f0 = root.path("forecasts").path(0);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("city", f0.path("city").asText(city));
        result.put("adcode", adcode);
        result.put("reportTime", f0.path("reporttime").asText(""));

        List<Map<String, Object>> forecasts = new ArrayList<>();
        for (JsonNode cast : f0.path("casts")) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", cast.path("date").asText(""));
            item.put("week", cast.path("week").asText(""));
            item.put("dayWeather", cast.path("dayweather").asText(""));
            item.put("nightWeather", cast.path("nightweather").asText(""));
            item.put("dayTemp", cast.path("daytemp").asText(""));
            item.put("nightTemp", cast.path("nighttemp").asText(""));
            item.put("dayWind", cast.path("daywind").asText(""));
            item.put("dayPower", cast.path("daypower").asText(""));
            forecasts.add(item);
        }
        result.put("forecasts", forecasts);

        try {
            cacheService.set(cacheKey,
                    new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(result),
                    Duration.ofHours(1));
        } catch (Exception ignored) {
            // 缓存失败不影响本次返回
        }
        return result;
    }

    /** 城市名 → adcode，带 24h 缓存 */
    private String resolveAdcode(String city) {
        String cacheKey = "weather:adcode:" + city;
        String cached = cacheService.get(cacheKey);
        if (StringUtils.hasText(cached)) return cached;
        String adcode = amapClient.adcodeOf(city);
        if (StringUtils.hasText(adcode)) {
            cacheService.set(cacheKey, adcode, Duration.ofHours(24));
        }
        return adcode;
    }
}
