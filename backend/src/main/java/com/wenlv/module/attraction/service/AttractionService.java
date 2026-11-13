package com.wenlv.module.attraction.service;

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

    public PageResult<Attraction> page(long page, long size, String keyword, String city, String level) {
        PageResult<Attraction> result = PageResult.of(searchService.search(page, size, keyword, city, level));
        result.getRecords().forEach(this::fillSignedCover);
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