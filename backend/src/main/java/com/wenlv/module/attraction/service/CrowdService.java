package com.wenlv.module.attraction.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wenlv.common.BusinessException;
import com.wenlv.module.attraction.entity.CrowdData;
import com.wenlv.module.attraction.entity.CrowdForecast;
import com.wenlv.module.attraction.mapper.CrowdDataMapper;
import com.wenlv.module.attraction.mapper.CrowdForecastMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

@Service
public class CrowdService {

    private final CrowdDataMapper crowdDataMapper;
    private final CrowdForecastMapper crowdForecastMapper;

    public CrowdService(CrowdDataMapper crowdDataMapper, CrowdForecastMapper crowdForecastMapper) {
        this.crowdDataMapper = crowdDataMapper;
        this.crowdForecastMapper = crowdForecastMapper;
    }

    /** 获取景区某天的人流量数据（按小时） */
    public List<CrowdData> getCrowdByDate(Long attractionId, LocalDate date) {
        LambdaQueryWrapper<CrowdData> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CrowdData::getAttractionId, attractionId)
               .eq(CrowdData::getDate, date)
               .orderByAsc(CrowdData::getHour);
        return crowdDataMapper.selectList(wrapper);
    }

    /** 获取当前实时人流量 */
    public Map<String, Object> getCurrentCrowd(Long attractionId) {
        int currentHour = LocalTime.now().getHour();
        LocalDate today = LocalDate.now();

        LambdaQueryWrapper<CrowdData> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CrowdData::getAttractionId, attractionId)
               .eq(CrowdData::getDate, today)
               .le(CrowdData::getHour, currentHour)
               .orderByDesc(CrowdData::getHour)
               .last("LIMIT 1");
        CrowdData current = crowdDataMapper.selectOne(wrapper);

        Map<String, Object> result = new HashMap<>();
        if (current != null) {
            result.put("count", current.getCrowdCount());
            result.put("level", current.getCrowdLevel());
            result.put("capacity", current.getCapacity());
            result.put("utilization", Math.round(current.getCrowdCount() * 100.0 / current.getCapacity()));
            result.put("weather", current.getWeather());
            result.put("temperature", current.getTemperature());
        } else {
            result.put("count", 0);
            result.put("level", "low");
            result.put("capacity", 10000);
            result.put("utilization", 0);
        }
        return result;
    }

    /** 获取最近7天人流量趋势 */
    public List<Map<String, Object>> getWeekTrend(Long attractionId) {
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(6);
        LambdaQueryWrapper<CrowdData> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CrowdData::getAttractionId, attractionId)
               .between(CrowdData::getDate, start, end)
               .orderByAsc(CrowdData::getDate)
               .orderByAsc(CrowdData::getHour);
        List<CrowdData> list = crowdDataMapper.selectList(wrapper);

        // 按日期聚合：取每天峰值
        Map<LocalDate, Integer> dailyMax = new LinkedHashMap<>();
        for (CrowdData cd : list) {
            dailyMax.merge(cd.getDate(), cd.getCrowdCount(), Math::max);
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<LocalDate, Integer> entry : dailyMax.entrySet()) {
            Map<String, Object> item = new HashMap<>();
            item.put("date", entry.getKey().toString());
            item.put("maxCount", entry.getValue());
            result.add(item);
        }
        return result;
    }

    /** 获取最佳游览时段建议 */
    public CrowdForecast getForecast(Long attractionId, LocalDate date) {
        LambdaQueryWrapper<CrowdForecast> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CrowdForecast::getAttractionId, attractionId)
               .eq(CrowdForecast::getDate, date);
        CrowdForecast forecast = crowdForecastMapper.selectOne(wrapper);
        if (forecast == null) {
            // 动态生成建议
            forecast = generateForecast(attractionId, date);
        }
        return forecast;
    }

    /** 获取多个景区的热力图数据（用于地图叠加） */
    public List<Map<String, Object>> getHeatmapData(String city) {
        LocalDate today = LocalDate.now();
        int currentHour = LocalTime.now().getHour();

        LambdaQueryWrapper<CrowdData> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CrowdData::getDate, today)
               .eq(CrowdData::getHour, currentHour);
        if (city != null && !city.isEmpty()) {
            // 通过 attractionId 关联景区城市过滤
        }
        List<CrowdData> list = crowdDataMapper.selectList(wrapper);

        List<Map<String, Object>> result = new ArrayList<>();
        for (CrowdData cd : list) {
            Map<String, Object> item = new HashMap<>();
            item.put("attractionId", cd.getAttractionId());
            item.put("count", cd.getCrowdCount());
            item.put("level", cd.getCrowdLevel());
            result.add(item);
        }
        return result;
    }

    private CrowdForecast generateForecast(Long attractionId, LocalDate date) {
        List<CrowdData> dayData = getCrowdByDate(attractionId, date);
        if (dayData.isEmpty()) {
            CrowdForecast f = new CrowdForecast();
            f.setAttractionId(attractionId);
            f.setDate(date);
            f.setBestHourStart(9);
            f.setBestHourEnd(11);
            f.setExpectedLevel("low");
            f.setRecommendation("暂无历史数据，建议上午9:00-11:00游览");
            f.setConfidence(java.math.BigDecimal.valueOf(0.5));
            return f;
        }

        // 找最低人流量时段
        CrowdData minCrowd = dayData.stream()
                .min(Comparator.comparingInt(CrowdData::getCrowdCount))
                .orElse(dayData.get(0));
        CrowdData maxCrowd = dayData.stream()
                .max(Comparator.comparingInt(CrowdData::getCrowdCount))
                .orElse(dayData.get(0));

        CrowdForecast forecast = new CrowdForecast();
        forecast.setAttractionId(attractionId);
        forecast.setDate(date);
        forecast.setBestHourStart(minCrowd.getHour());
        forecast.setBestHourEnd(Math.min(minCrowd.getHour() + 2, 18));
        forecast.setExpectedLevel(maxCrowd.getCrowdLevel());

        String rec = String.format("最佳游览时段 %d:00-%d:00（人数约%d），避开 %d:00-%d:00 高峰时段（人数约%d）",
                minCrowd.getHour(), Math.min(minCrowd.getHour() + 2, 18), minCrowd.getCrowdCount(),
                maxCrowd.getHour(), maxCrowd.getHour() + 2, maxCrowd.getCrowdCount());
        forecast.setRecommendation(rec);
        forecast.setConfidence(java.math.BigDecimal.valueOf(0.85));
        return forecast;
    }
}
