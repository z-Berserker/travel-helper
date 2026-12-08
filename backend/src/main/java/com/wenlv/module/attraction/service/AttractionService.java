package com.wenlv.module.attraction.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wenlv.common.BusinessException;
import com.wenlv.common.PageResult;
import com.wenlv.module.attraction.entity.Attraction;
import com.wenlv.module.attraction.mapper.AttractionMapper;
import com.wenlv.search.SearchService;
import com.wenlv.storage.FileStorageService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 景区业务服务。
 */
@Service
public class AttractionService {

    private final AttractionMapper attractionMapper;
    private final SearchService searchService;
    private final FileStorageService fileStorageService;

    public AttractionService(AttractionMapper attractionMapper,
                             SearchService searchService,
                             FileStorageService fileStorageService) {
        this.attractionMapper = attractionMapper;
        this.searchService = searchService;
        this.fileStorageService = fileStorageService;
    }

    public PageResult<Attraction> page(long page, long size, String keyword, String city, String province,
                                       String level, String category, BigDecimal minPrice, BigDecimal maxPrice,
                                       String sortBy, String sortOrder) {
        PageResult<Attraction> result = PageResult.of(
                searchService.search(page, size, keyword, city, province, level, category, minPrice, maxPrice,
                        sortBy, sortOrder));
        result.getRecords().forEach(this::fillSignedCover);
        return result;
    }

    public List<Map<String, Object>> regions() {
        List<Attraction> list = attractionMapper.selectList(new LambdaQueryWrapper<Attraction>()
                .select(Attraction::getProvince, Attraction::getCity));

        Map<String, java.util.Set<String>> temp = new LinkedHashMap<>();
        for (Attraction item : list) {
            String prov = item.getProvince();
            String c = item.getCity();
            if (StringUtils.hasText(prov) && StringUtils.hasText(c)) {
                temp.computeIfAbsent(prov, k -> new java.util.LinkedHashSet<>()).add(c);
            }
        }
        List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (Map.Entry<String, java.util.Set<String>> entry : temp.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("province", entry.getKey());
            item.put("cities", new java.util.ArrayList<>(entry.getValue()));
            result.add(item);
        }
        return result;
    }

    public Map<String, Object> stats() {
        List<Attraction> list = attractionMapper.selectList(new LambdaQueryWrapper<Attraction>()
                .select(Attraction::getCity, Attraction::getLevel, Attraction::getTicketPrice));
        long total = list.size();
        long cities = list.stream()
                .map(Attraction::getCity)
                .filter(StringUtils::hasText)
                .distinct()
                .count();
        long fiveA = list.stream().filter(item -> "5A".equals(item.getLevel())).count();
        List<Attraction> pricedList = list.stream()
                .filter(item -> item.getTicketPrice() != null
                        && item.getTicketPrice().compareTo(BigDecimal.ZERO) > 0)
                .collect(Collectors.toList());
        double avg = pricedList.stream()
                .map(Attraction::getTicketPrice)
                .mapToDouble(BigDecimal::doubleValue)
                .average()
                .orElse(0D);
        Map<String, Long> cityCounts = list.stream()
                .filter(item -> StringUtils.hasText(item.getCity()))
                .collect(Collectors.groupingBy(Attraction::getCity, Collectors.counting()));
        List<Map<String, Object>> distribution = cityCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(8)
                .map(entry -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("name", entry.getKey());
                    item.put("value", entry.getValue());
                    return item;
                })
                .collect(Collectors.toList());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("cities", cities);
        result.put("fiveA", fiveA);
        result.put("pricedCount", pricedList.size());
        result.put("avgPrice", String.format(Locale.ROOT, "%.2f", avg));
        result.put("cityDistribution", distribution);
        return result;
    }

    public Attraction getById(Long id) {
        Attraction attraction = attractionMapper.selectById(id);
        if (attraction == null) {
            throw new BusinessException(404, "景区不存在");
        }
        fillSignedCover(attraction);
        return attraction;
    }

    /**
     * 附近景区检索：按球面距离（Haversine）排序，供语音导览 GPS 围栏使用。
     *
     * @param latitude  当前纬度
     * @param longitude 当前经度
     * @param radiusKm  围栏半径（公里，限制在 0.1~50）
     * @param limit     返回条数上限（限制在 1~50）
     */
    public List<Map<String, Object>> nearby(double latitude, double longitude, double radiusKm, int limit) {
        double safeRadius = Math.max(0.1, Math.min(radiusKm, 50));
        int safeLimit = Math.max(1, Math.min(limit, 50));
        List<Attraction> list = attractionMapper.selectList(new LambdaQueryWrapper<Attraction>()
                .eq(Attraction::getStatus, 1)
                .isNotNull(Attraction::getLatitude)
                .isNotNull(Attraction::getLongitude));

        List<Map<String, Object>> result = list.stream()
                .map(item -> {
                    double distance = distanceKm(latitude, longitude,
                            item.getLatitude().doubleValue(), item.getLongitude().doubleValue());
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", item.getId());
                    map.put("name", item.getName());
                    map.put("city", item.getCity());
                    map.put("province", item.getProvince());
                    map.put("level", item.getLevel());
                    map.put("category", item.getCategory());
                    map.put("description", item.getDescription());
                    map.put("openTime", item.getOpenTime());
                    map.put("ticketPrice", item.getTicketPrice());
                    map.put("latitude", item.getLatitude());
                    map.put("longitude", item.getLongitude());
                    map.put("coverImage", item.getCoverImage());
                    map.put("address", item.getAddress());
                    map.put("rating", item.getRating());
                    map.put("heat", item.getHeat());
                    map.put("distanceKm", Math.round(distance * 100D) / 100D);
                    return map;
                })
                .filter(item -> ((Double) item.get("distanceKm")) <= safeRadius)
                .sorted(java.util.Comparator.comparingDouble(item -> (Double) item.get("distanceKm")))
                .limit(safeLimit)
                .collect(Collectors.toList());

        for (Map<String, Object> item : result) {
            Object cover = item.get("coverImage");
            if (cover != null && StringUtils.hasText(cover.toString())) {
                item.put("coverImageSigned", fileStorageService.signedUrl(cover.toString()));
            }
        }
        return result;
    }

    /** Haversine 球面距离（公里） */
    private double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double earthRadius = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return earthRadius * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    public Attraction create(Attraction attraction) {
        validate(attraction);
        if (attraction.getStatus() == null) {
            attraction.setStatus(1);
        }
        if (attraction.getRating() == null) {
            attraction.setRating(new BigDecimal("5.0"));
        }
        if (attraction.getHeat() == null) {
            attraction.setHeat(0);
        }
        if (attraction.getTicketPrice() == null) {
            attraction.setTicketPrice(BigDecimal.ZERO);
        }
        attraction.setCreateTime(LocalDateTime.now());
        attraction.setUpdateTime(LocalDateTime.now());
        attraction.setDeleted(0);
        attractionMapper.insert(attraction);
        fillSignedCover(attraction);
        return attraction;
    }

    public Attraction update(Long id, Attraction attraction) {
        getById(id);
        validate(attraction);
        attraction.setId(id);
        attraction.setUpdateTime(LocalDateTime.now());
        attractionMapper.updateById(attraction);
        return getById(id);
    }

    public void delete(Long id) {
        getById(id);
        attractionMapper.deleteById(id);
    }

    private void fillSignedCover(Attraction attraction) {
        if (StringUtils.hasText(attraction.getCoverImage())) {
            attraction.setCoverImageSigned(fileStorageService.signedUrl(attraction.getCoverImage()));
        }
    }

    private void validate(Attraction attraction) {
        if (!StringUtils.hasText(attraction.getName())) {
            throw new BusinessException(400, "景区名称不能为空");
        }
        if (!StringUtils.hasText(attraction.getCity())) {
            throw new BusinessException(400, "所在城市不能为空");
        }
    }
}