package com.wenlv.weather;

import com.wenlv.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 【高德地图接入-天气接口】城市天气预报，供行程页天气提醒与 AI 行程规划使用。
 */
@RestController
@RequestMapping("/api/v1/weather")
public class WeatherController {

    private final WeatherService weatherService;

    public WeatherController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    @GetMapping
    public Result<Map<String, Object>> forecast(@RequestParam String city) {
        return Result.ok(weatherService.forecast(city));
    }
}
