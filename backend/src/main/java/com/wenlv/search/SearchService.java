package com.wenlv.search;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.wenlv.module.attraction.entity.Attraction;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 【华为云接入-搜索预留】本地用 MySQL LIKE，云端预留 CSS。
 */
public interface SearchService {

    IPage<Attraction> search(long page, long size, String keyword, String city, String province,
                             String level, String category, BigDecimal minPrice, BigDecimal maxPrice,
                             String sortBy, String sortOrder);

    /**
     * 表头排序白名单（点击列头排序）：
     * - city/province/level 为“分组聚合”语义：同省/同城/同等级排在一起，组内按热度从高到低；
     * - rating/price/heat/name 为数值/文本排序，默认降序，可切升序。
     * 非法字段一律回退默认热度降序。
     */
    static void applyAttractionSort(LambdaQueryWrapper<Attraction> wrapper, String sortBy, String sortOrder) {
        Map<String, SFunction<Attraction, ?>> sortMap = new LinkedHashMap<>();
        sortMap.put("name", Attraction::getName);
        sortMap.put("city", Attraction::getCity);
        sortMap.put("province", Attraction::getProvince);
        sortMap.put("level", Attraction::getLevel);
        sortMap.put("price", Attraction::getTicketPrice);
        sortMap.put("rating", Attraction::getRating);
        sortMap.put("heat", Attraction::getHeat);
        String key = (sortBy == null || sortBy.isBlank()) ? "heat" : sortBy;
        SFunction<Attraction, ?> field = sortMap.get(key);
        boolean asc = "asc".equalsIgnoreCase(sortOrder);
        if (field == null) {
            wrapper.orderByDesc(Attraction::getHeat).orderByDesc(Attraction::getId);
            return;
        }
        // 中文文本列（名称/城市/省份）用 GBK 转换排序 ≈ 拼音序：
        // 点“城市”后 北京/百色/包头(B) 等聚在最前，广东(G)、云南(Y) 整组相邻，而不是按 Unicode 码点乱序
        if ("name".equals(key) || "city".equals(key) || "province".equals(key)) {
            String dir = asc ? "ASC" : "DESC";
            wrapper.last("ORDER BY CONVERT(`" + key + "` USING gbk) " + dir + ", heat DESC, id DESC");
            return;
        }
        if (asc) {
            wrapper.orderByAsc(field);
        } else {
            wrapper.orderByDesc(field);
        }
        if ("city".equals(key) || "province".equals(key) || "level".equals(key)) {
            wrapper.orderByDesc(Attraction::getHeat).orderByDesc(Attraction::getId);
        } else {
            wrapper.orderByDesc(Attraction::getId);
        }
    }
}
