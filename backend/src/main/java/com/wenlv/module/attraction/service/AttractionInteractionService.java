package com.wenlv.module.attraction.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wenlv.audit.ContentAuditService;
import com.wenlv.common.BusinessException;
import com.wenlv.module.attraction.entity.Attraction;
import com.wenlv.module.attraction.entity.AttractionReview;
import com.wenlv.module.attraction.entity.AttractionVisit;
import com.wenlv.module.attraction.mapper.AttractionMapper;
import com.wenlv.module.attraction.mapper.AttractionReviewMapper;
import com.wenlv.module.attraction.mapper.AttractionVisitMapper;
import com.wenlv.module.user.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 景区互动服务：评论/评分 + 打卡足迹。
 */
@Service
@DS("tourism")
public class AttractionInteractionService {

    private final AttractionReviewMapper reviewMapper;
    private final AttractionVisitMapper visitMapper;
    private final AttractionMapper attractionMapper;
    private final ContentAuditService contentAuditService;

    public AttractionInteractionService(AttractionReviewMapper reviewMapper,
                                        AttractionVisitMapper visitMapper,
                                        AttractionMapper attractionMapper,
                                        ContentAuditService contentAuditService) {
        this.reviewMapper = reviewMapper;
        this.visitMapper = visitMapper;
        this.attractionMapper = attractionMapper;
        this.contentAuditService = contentAuditService;
    }

    private String displayName(User user) {
        return user.getNickname() != null && !user.getNickname().isBlank()
                ? user.getNickname() : user.getUsername();
    }

    // ---------------- 评论 ----------------

    public List<AttractionReview> reviews(Long attractionId) {
        return reviewMapper.selectList(new LambdaQueryWrapper<AttractionReview>()
                .eq(AttractionReview::getAttractionId, attractionId)
                .orderByDesc(AttractionReview::getCreateTime));
    }

    /** 发表评论：内容审核 + 评分范围校验 + 回写景区均分 */
    @Transactional(rollbackFor = Exception.class)
    public AttractionReview addReview(Long attractionId, User user, AttractionReview review) {
        Attraction attraction = attractionMapper.selectById(attractionId);
        if (attraction == null) {
            throw new BusinessException(404, "景区不存在");
        }
        if (!StringUtils.hasText(review.getContent())) {
            throw new BusinessException(400, "评论内容不能为空");
        }
        if (!contentAuditService.isSafe(review.getContent())) {
            throw new BusinessException(400, "评论包含敏感内容，请调整后再发布");
        }
        if (review.getRating() == null) {
            review.setRating(new BigDecimal("5.0"));
        } else if (review.getRating().compareTo(BigDecimal.ZERO) < 0
                || review.getRating().compareTo(new BigDecimal("5")) > 0) {
            throw new BusinessException(400, "评分范围 0~5");
        }
        review.setAttractionId(attractionId);
        review.setUserId(user.getId());
        review.setUserName(displayName(user));
        review.setCreateTime(LocalDateTime.now());
        review.setDeleted(0);
        reviewMapper.insert(review);
        refreshRating(attractionId);
        return review;
    }

    /** 重算景区均分（1 位小数）并回写 attraction.rating */
    private void refreshRating(Long attractionId) {
        List<AttractionReview> all = reviewMapper.selectList(new LambdaQueryWrapper<AttractionReview>()
                .eq(AttractionReview::getAttractionId, attractionId)
                .isNotNull(AttractionReview::getRating));
        if (all.isEmpty()) return;
        double avg = all.stream()
                .mapToDouble(r -> r.getRating().doubleValue())
                .average().orElse(0D);
        Attraction update = new Attraction();
        update.setId(attractionId);
        update.setRating(BigDecimal.valueOf(avg).setScale(1, RoundingMode.HALF_UP));
        update.setUpdateTime(LocalDateTime.now());
        attractionMapper.updateById(update);
    }

    // ---------------- 打卡足迹 ----------------

    /** 打卡（幂等：重复打卡返回已有记录） */
    @Transactional(rollbackFor = Exception.class)
    public AttractionVisit checkin(Long attractionId, User user) {
        if (attractionMapper.selectById(attractionId) == null) {
            throw new BusinessException(404, "景区不存在");
        }
        AttractionVisit existing = visitMapper.selectOne(new LambdaQueryWrapper<AttractionVisit>()
                .eq(AttractionVisit::getUserId, user.getId())
                .eq(AttractionVisit::getAttractionId, attractionId));
        if (existing != null) {
            return existing;
        }
        AttractionVisit visit = new AttractionVisit();
        visit.setUserId(user.getId());
        visit.setAttractionId(attractionId);
        visit.setVisitDate(LocalDate.now());
        visit.setCreateTime(LocalDateTime.now());
        visitMapper.insert(visit);
        return visit;
    }

    /** 取消打卡（物理删除） */
    public void removeCheckin(Long attractionId, User user) {
        visitMapper.delete(new LambdaQueryWrapper<AttractionVisit>()
                .eq(AttractionVisit::getUserId, user.getId())
                .eq(AttractionVisit::getAttractionId, attractionId));
    }

    /**
     * 我的足迹：打卡过的景区（含名称/坐标/封面，供足迹地图打点）+ 已打卡景区 id 集合。
     */
    public Map<String, Object> myVisits(User user) {
        List<AttractionVisit> visits = visitMapper.selectList(new LambdaQueryWrapper<AttractionVisit>()
                .eq(AttractionVisit::getUserId, user.getId())
                .orderByDesc(AttractionVisit::getVisitDate));
        if (visits.isEmpty()) {
            return Map.of("visits", Collections.emptyList(), "attractionIds", Collections.emptyList());
        }
        List<Long> ids = visits.stream().map(AttractionVisit::getAttractionId).distinct()
                .collect(Collectors.toList());
        List<Attraction> attractions = attractionMapper.selectBatchIds(ids);
        Map<Long, Attraction> map = attractions.stream()
                .collect(Collectors.toMap(Attraction::getId, a -> a));

        List<Map<String, Object>> result = new ArrayList<>();
        for (AttractionVisit v : visits) {
            Attraction a = map.get(v.getAttractionId());
            if (a == null) continue;
            Map<String, Object> item = new java.util.LinkedHashMap<>();
            item.put("attractionId", v.getAttractionId());
            item.put("name", a.getName());
            item.put("city", a.getCity());
            item.put("level", a.getLevel());
            item.put("latitude", a.getLatitude());
            item.put("longitude", a.getLongitude());
            item.put("coverImage", a.getCoverImage());
            item.put("visitDate", v.getVisitDate() == null ? null : v.getVisitDate().toString());
            result.add(item);
        }
        return Map.of("visits", result, "attractionIds", ids);
    }

    /** 当前用户是否已打卡某景区 */
    public boolean hasCheckedIn(Long attractionId, Long userId) {
        return visitMapper.selectCount(new LambdaQueryWrapper<AttractionVisit>()
                .eq(AttractionVisit::getUserId, userId)
                .eq(AttractionVisit::getAttractionId, attractionId)) > 0;
    }
}
