package com.wenlv.controller;

import com.wenlv.common.Result;
import com.wenlv.module.attraction.service.CrowdService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/crowd")
public class CrowdController {

    private final CrowdService crowdService;

    public CrowdController(CrowdService crowdService) {
        this.crowdService = crowdService;
    }

    /** 获取景区某天的人流量数据（按小时） */
    @GetMapping("/{attractionId}/daily")
    public Result<List<Map<String, Object>>> getDailyCrowd(
            @PathVariable Long attractionId,
            @RequestParam(required = false) String date) {
        LocalDate d = date != null ? LocalDate.parse(date) : LocalDate.now();
        return Result.ok(crowdService.getCrowdByDate(attractionId, d)
                .stream().map(cd -> {
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("hour", cd.getHour());
                    m.put("count", cd.getCrowdCount());
                    m.put("level", cd.getCrowdLevel());
                    m.put("weather", cd.getWeather());
                    m.put("temperature", cd.getTemperature());
                    return m;
                }).toList());
    }

    /** 获取当前实时人流量 */
    @GetMapping("/{attractionId}/current")
    public Result<Map<String, Object>> getCurrentCrowd(@PathVariable Long attractionId) {
        return Result.ok(crowdService.getCurrentCrowd(attractionId));
    }

    /** 获取最近7天人流量趋势 */
    @GetMapping("/{attractionId}/trend")
    public Result<List<Map<String, Object>>> getWeekTrend(@PathVariable Long attractionId) {
        return Result.ok(crowdService.getWeekTrend(attractionId));
    }

    /** 获取最佳游览时段建议 */
    @GetMapping("/{attractionId}/forecast")
    public Result<Map<String, Object>> getForecast(
            @PathVariable Long attractionId,
            @RequestParam(required = false) String date) {
        LocalDate d = date != null ? LocalDate.parse(date) : LocalDate.now();
        var forecast = crowdService.getForecast(attractionId, d);
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("bestHourStart", forecast.getBestHourStart());
        m.put("bestHourEnd", forecast.getBestHourEnd());
        m.put("expectedLevel", forecast.getExpectedLevel());
        m.put("recommendation", forecast.getRecommendation());
        m.put("confidence", forecast.getConfidence());
        return Result.ok(m);
    }

    /** 获取热力图数据（用于地图叠加） */
    @GetMapping("/heatmap")
    public Result<List<Map<String, Object>>> getHeatmap(
            @RequestParam(required = false) String city) {
        return Result.ok(crowdService.getHeatmapData(city));
    }

    /** 人流预警：容量利用率超阈值或拥挤等级 high/peak 的景区（Dashboard 告警卡片） */
    @GetMapping("/alerts")
    public Result<List<Map<String, Object>>> getAlerts() {
        return Result.ok(crowdService.getAlerts());
    }

    /** 景区 × 24小时 人流热力矩阵（Dashboard echarts heatmap） */
    @GetMapping("/heatmap-matrix")
    public Result<Map<String, Object>> getHeatmapMatrix() {
        return Result.ok(crowdService.getHeatmapMatrix());
    }
}
