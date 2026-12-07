package com.wenlv.search;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wenlv.module.attraction.entity.Attraction;
import com.wenlv.module.attraction.mapper.AttractionMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;

/**
 * 【华为云接入-CSS实现】仅在 cloud profile 生效。
 * TODO 接入云搜索服务 CSS，替换为全文/向量检索；当前为保证云端可用暂走 MySQL。
 */
@Service
@Profile("cloud")
public class CssSearchService implements SearchService {

    private final AttractionMapper attractionMapper;

    public CssSearchService(AttractionMapper attractionMapper) {
        this.attractionMapper = attractionMapper;
    }

    @Override
    public IPage<Attraction> search(long page, long size, String keyword, String city, String province,
                                   String level, String category, BigDecimal minPrice, BigDecimal maxPrice,
                                   String sortBy, String sortOrder) {
        Page<Attraction> pager = new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100));
        LambdaQueryWrapper<Attraction> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(Attraction::getName, keyword)
                    .or().like(Attraction::getCity, keyword)
                    .or().like(Attraction::getDescription, keyword));
        }
        if (StringUtils.hasText(city)) {
            wrapper.eq(Attraction::getCity, city);
        }
        if (StringUtils.hasText(province)) {
            wrapper.eq(Attraction::getProvince, province);
        }
        if (StringUtils.hasText(level)) {
            wrapper.eq(Attraction::getLevel, level);
        }
        if (StringUtils.hasText(category)) {
            wrapper.eq(Attraction::getCategory, category);
        }
        if (minPrice != null) {
            wrapper.ge(Attraction::getTicketPrice, minPrice);
        }
        if (maxPrice != null) {
            wrapper.le(Attraction::getTicketPrice, maxPrice);
        }
        SearchService.applyAttractionSort(wrapper, sortBy, sortOrder);
        return attractionMapper.selectPage(pager, wrapper);
    }
}