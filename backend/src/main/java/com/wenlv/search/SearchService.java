package com.wenlv.search;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wenlv.module.attraction.entity.Attraction;
import java.math.BigDecimal;

/**
 * 【华为云接入-搜索预留】本地用 MySQL LIKE，云端预留 CSS。
 */
public interface SearchService {

    IPage<Attraction> search(long page, long size, String keyword, String city, String province,
                             String level, String category, BigDecimal minPrice, BigDecimal maxPrice);
}