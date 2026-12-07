package com.wenlv.module.attraction.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wenlv.common.BusinessException;
import com.wenlv.module.attraction.entity.Attraction;
import com.wenlv.module.attraction.entity.CrowdData;
import com.wenlv.module.attraction.entity.CrowdForecast;
import com.wenlv.module.attraction.mapper.AttractionMapper;
import com.wenlv.module.attraction.mapper.CrowdDataMapper;
import com.wenlv.module.attraction.mapper.CrowdForecastMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CrowdService {

    /** 人流预警阈值：容量利用率超过 80% 判定为预警 */
    public static final int ALERT_UTILIZATION_THRESHOLD = 80;
    private static final List<String> ALERT_LEVELS = List.of("high", "peak");

    private final CrowdDataMapper crowdDataMapper;
    private final CrowdForecastMapper crowdForecastMapper;
    private final AttractionMapper attractionMapper;

    public CrowdService(CrowdDataMapper crowdDataMapper, CrowdForecastMapper crowdForecastMapper,
                        AttractionMapper attractionMapper) {
        this.crowdDataMapper = crowdDataMapper;
        this.crowdForecastMapper = crowdForecastMapper;
        this.attractionMapper = attractionMapper;
    }

    /**
     * 人流预警列表：今日当前时刻，容量利用率超阈值或拥挤等级为 high/peak 的景区。
     * 供 Dashboard 阈值告警卡片展示。
     */
    public List<Map<String, Object>> getAlerts() {
        LocalDate today = LocalDate.now();
        int currentHour = LocalTime.now().getHour();

        // 人流数据仅覆盖景区营业时段（如 10~18 时）：当前小时无记录时，
        // 回退到今日最近有数据的小时，避免把「时段无数据」误判成「客流平稳」
        Long hourRows = crowdDataMapper.selectCount(new LambdaQueryWrapper<CrowdData>()
                .eq(CrowdData::getDate, today)
                .eq(CrowdData::getHour, currentHour));
        Integer effectiveHour = currentHour;
        if (hourRows == null || hourRows == 0) {
            List<Integer> hours = crowdDataMapper.selectObjs(new LambdaQueryWrapper<CrowdData>()
                            .select(CrowdData::getHour)
                            .eq(CrowdData::getDate, today)
                            .groupBy(CrowdData::getHour))
                    .stream()
                    .filter(java.util.Objects::nonNull)
                    .map(o -> ((Number) o).intValue())
                    .toList();
            // 优先取当前小时之前最近的数据时段；若数据时段全在未来（如清晨访问）取最早时段
            effectiveHour = hours.stream().filter(h -> h <= currentHour)
                    .max(Integer::compareTo)
                    .orElse(hours.stream().min(Integer::compareTo).orElse(null));
        }
        if (effectiveHour == null) return List.of();

        LambdaQueryWrapper<CrowdData> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CrowdData::getDate, today)
                .eq(CrowdData::getHour, effectiveHour);
        List<CrowdData> list = crowdDataMapper.selectList(wrapper);

        List<Long> hitIds = new ArrayList<>();
        for (CrowdData cd : list) {
            if (cd.getCapacity() == null || cd.getCapacity() <= 0) continue;
            int utilization = (int) Math.round(cd.getCrowdCount() * 100.0 / cd.getCapacity());
            if (utilization >= ALERT_UTILIZATION_THRESHOLD || ALERT_LEVELS.contains(cd.getCrowdLevel())) {
                hitIds.add(cd.getAttractionId());
            }
        }
        Map<Long, Attraction> attractions = hitIds.isEmpty() ? Map.of()
                : attractionMapper.selectBatchIds(hitIds).stream()
                        .collect(Collectors.toMap(Attraction::getId, a -> a));

        List<Map<String, Object>> result = new ArrayList<>();
        for (CrowdData cd : list) {
            if (!hitIds.contains(cd.getAttractionId())) continue;
            Attraction a = attractions.get(cd.getAttractionId());
            int utilization = (int) Math.round(cd.getCrowdCount() * 100.0 / cd.getCapacity());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("attractionId", cd.getAttractionId());
            item.put("name", a != null ? a.getName() : "未知景区");
            item.put("city", a != null ? a.getCity() : "");
            item.put("hour", cd.getHour());
            item.put("count", cd.getCrowdCount());
            item.put("capacity", cd.getCapacity());
            item.put("utilization", utilization);
            item.put("level", cd.getCrowdLevel());
            result.add(item);
        }
        // 按利用率降序，最挤的排前面
        result.sort((x, y) -> Integer.compare((int) y.get("utilization"), (int) x.get("utilization")));
        return result;
    }

    /**
     * 热力矩阵：今日人流最多的前 N 个景区 × 24 小时的人流量矩阵。
     * 供 Dashboard echarts heatmap 展示。
     */
    public Map<String, Object> getHeatmapMatrix() {
        LocalDate today = LocalDate.now();
        LambdaQueryWrapper<CrowdData> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CrowdData::getDate, today).orderByAsc(CrowdData::getHour);
        List<CrowdData> list = crowdDataMapper.selectList(wrapper);

        // 按景区分组，取当日记录最多（即数据最全）的前 8 个景区
        Map<Long, List<CrowdData>> byAttraction = new LinkedHashMap<>();
        for (CrowdData cd : list) {
            byAttraction.computeIfAbsent(cd.getAttractionId(), k -> new ArrayList<>()).add(cd);
        }
        // 取当日客流峰值最高的前 8 个景区（按记录数排序无区分度——每景区每日记录数相同，
        // 并列时取到的景区分布随机，曾出现全是同一地市的情况）
        List<Long> topIds = byAttraction.entrySet().stream()
                .sorted((a, b) -> Integer.compare(
                        b.getValue().stream().mapToInt(CrowdData::getCrowdCount).max().orElse(0),
                        a.getValue().stream().mapToInt(CrowdData::getCrowdCount).max().orElse(0)))
                .limit(8)
                .map(Map.Entry::getKey)
                .collect(java.util.stream.Collectors.toList());

        Map<Long, Attraction> attractions = topIds.isEmpty() ? Map.of()
                : attractionMapper.selectBatchIds(topIds).stream()
                        .collect(Collectors.toMap(Attraction::getId, a -> a));

        List<String> names = new ArrayList<>();
        List<List<Integer>> matrix = new ArrayList<>();
        for (Long id : topIds) {
            Attraction a = attractions.get(id);
            names.add(a != null ? a.getName() : "景区#" + id);
            Integer[] hours = new Integer[24];
            Arrays.fill(hours, 0);
            for (CrowdData cd : byAttraction.get(id)) {
                if (cd.getHour() != null && cd.getHour() >= 0 && cd.getHour() < 24) {
                    hours[cd.getHour()] = cd.getCrowdCount();
                }
            }
            matrix.add(Arrays.asList(hours));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", today.toString());
        result.put("attractions", names);
        result.put("hours", List.of(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23));
        result.put("matrix", matrix);
        return result;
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
