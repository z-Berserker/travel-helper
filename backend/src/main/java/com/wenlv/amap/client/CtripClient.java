package com.wenlv.amap.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 【携程酒店反查-统一客户端】封装携程移动端公开联想接口（globalsearch，无需鉴权）。
 * 用途：按酒店名 + 城市实时反查携程 hotelId，生成准确的详情页直链，
 *       修复存量 meituan_url 与酒店名称对应关系错乱的问题。
 *
 * 匹配判定（与 scripts/fetch_ctrip_db.js 四道规则一致的简化版）：
 *   A : 同城 + 名称 Dice 相似度 ≥ 0.5                 → 采用
 *   A2: 名称 Dice 相似度 ≥ 0.75（同城/改名旗舰店）     → 采用
 *   其余 → 不采用（返回 null，由前端降级提示）
 */
@Component
public class CtripClient {

    private static final String SUGGEST_URL =
            "https://m.ctrip.com/restapi/h5api/globalsearch/search?action=gsonline&source=globalonline&keyword=";

    private static final Set<String> BRAND_WORDS = Set.of(
            "酒店", "宾馆", "旅店", "公寓", "客栈", "民宿", "度假", "旅居", "饭店", "商务", "精品", "快捷", "连锁",
            "hostel", "hotel", "inn", "apartment", "oyo");

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 查询结果条目 */
    public record CtripHotel(String id, String name, String cityName, Double lat, Double lon) {
    }

    /**
     * 按名称联想搜索酒店，返回所有候选（type=hotel 条目）。
     * 失败/超时返回空列表（调用方降级）。
     */
    public List<CtripHotel> suggestHotels(String keyword) {
        try {
            String url = SUGGEST_URL + URLEncoder.encode(keyword, StandardCharsets.UTF_8)
                    + "&t=" + System.currentTimeMillis();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1")
                    .header("Accept", "application/json, text/plain, */*")
                    .header("Referer", "https://m.ctrip.com/")
                    .header("Accept-Language", "zh-CN,zh;q=0.9")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return List.of();
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode data = root.path("data");
            if (!data.isArray()) {
                return List.of();
            }
            List<CtripHotel> hotels = new ArrayList<>();
            for (JsonNode item : data) {
                if (!"hotel".equals(item.path("type").asText())) {
                    continue;
                }
                String id = item.path("id").asText("");
                if (id.isBlank()) {
                    continue;
                }
                Double lat = item.hasNonNull("lat") && item.get("lat").isNumber() ? item.get("lat").asDouble() : null;
                Double lon = item.hasNonNull("lon") && item.get("lon").isNumber() ? item.get("lon").asDouble() : null;
                hotels.add(new CtripHotel(id, item.path("word").asText(item.path("name").asText("")),
                        item.path("cityName").asText(""), lat, lon));
            }
            return hotels;
        } catch (Exception e) {
            return List.of();
        }
    }

    /**
     * 在候选中挑最佳匹配：同城 + 名称相似（Dice ≥ 0.5 或 ≥ 0.75 强名似）。
     * 找不到满足阈值的返回 null。
     */
    public CtripHotel bestMatch(String name, String city, Double lat, Double lng, List<CtripHotel> candidates) {
        String core = coreName(name);
        double best = 0;
        CtripHotel bestHotel = null;
        for (CtripHotel c : candidates) {
            double dice = dice(core, coreName(c.name()));
            boolean sameCity = isSameCity(city, c.cityName());
            Double dist = (lat != null && lng != null && c.lat() != null && c.lon() != null)
                    ? km(lat, lng, c.lat(), c.lon()) : null;
            boolean gradeA = sameCity && dice >= 0.5 && (dist == null || dist <= 5);
            boolean gradeA2 = dice >= 0.75;
            if ((gradeA || gradeA2) && dice > best) {
                best = dice;
                bestHotel = c;
            }
        }
        return bestHotel;
    }

    /** 名称归一化：去括号/标点/品牌词，小写 */
    private String coreName(String s) {
        if (s == null) return "";
        String v = s.replaceAll("（[^）]*）|\\([^)]*\\)", "")
                .toLowerCase()
                .replaceAll("[\\s,，。.\\-—~&#+()\\[\\]{}<>《》\"'·！!?？:：/|]", "");
        for (String w : BRAND_WORDS) {
            v = v.replace(w, "");
        }
        return v;
    }

    /** Dice 二元组相似度（与爬虫脚本一致） */
    private double dice(String a, String b) {
        if (a == null || b == null || a.length() < 2 || b.length() < 2) {
            return a != null && b != null && a.equals(b) ? 1.0 : 0.0;
        }
        Map<String, Integer> ma = bigrams(a);
        Map<String, Integer> mb = bigrams(b);
        int overlap = 0;
        for (Map.Entry<String, Integer> e : ma.entrySet()) {
            overlap += Math.min(e.getValue(), mb.getOrDefault(e.getKey(), 0));
        }
        int total = ma.values().stream().mapToInt(Integer::intValue).sum()
                + mb.values().stream().mapToInt(Integer::intValue).sum();
        return total == 0 ? 0.0 : (2.0 * overlap) / total;
    }

    private Map<String, Integer> bigrams(String s) {
        Map<String, Integer> m = new HashMap<>();
        for (int i = 0; i < s.length() - 1; i++) {
            String g = s.substring(i, i + 2);
            m.merge(g, 1, Integer::sum);
        }
        return m;
    }

    /** 城市名前缀互匹配（忽略"市"后缀） */
    private boolean isSameCity(String city, String ctripCityName) {
        if (city == null || city.isBlank() || ctripCityName == null || ctripCityName.isBlank()) {
            return false;
        }
        String a = city.replace("市", "");
        String b = ctripCityName.replace("市", "");
        return b.startsWith(a) || a.startsWith(b);
    }

    /** 两坐标球面距离（km），任一为空返回 null */
    private Double km(Double lat1, Double lng1, Double lat2, Double lng2) {
        if (lat1 == null || lng1 == null || lat2 == null || lng2 == null) {
            return null;
        }
        double radLat1 = Math.toRadians(lat1);
        double radLat2 = Math.toRadians(lat2);
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(radLat1) * Math.cos(radLat2) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
