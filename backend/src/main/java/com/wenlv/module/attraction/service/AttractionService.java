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