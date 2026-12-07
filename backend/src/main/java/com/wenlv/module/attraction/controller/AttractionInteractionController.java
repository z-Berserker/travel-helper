package com.wenlv.module.attraction.controller;

import com.wenlv.common.Result;
import com.wenlv.module.attraction.entity.AttractionReview;
import com.wenlv.module.attraction.entity.AttractionVisit;
import com.wenlv.module.attraction.service.AttractionInteractionService;
import com.wenlv.module.user.entity.User;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 景区互动接口：评论/评分 + 打卡足迹。
 */
@RestController
@RequestMapping("/api/v1/attractions")
public class AttractionInteractionController {

    private final AttractionInteractionService interactionService;

    public AttractionInteractionController(AttractionInteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @GetMapping("/{id}/reviews")
    public Result<List<AttractionReview>> reviews(@PathVariable Long id) {
        return Result.ok(interactionService.reviews(id));
    }

    @PostMapping("/{id}/reviews")
    public Result<AttractionReview> addReview(@AuthenticationPrincipal User user,
                                              @PathVariable Long id,
                                              @RequestBody AttractionReview review) {
        return Result.ok(interactionService.addReview(id, user, review));
    }

    @PostMapping("/{id}/checkin")
    public Result<AttractionVisit> checkin(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return Result.ok(interactionService.checkin(id, user));
    }

    @DeleteMapping("/{id}/checkin")
    public Result<Void> cancelCheckin(@AuthenticationPrincipal User user, @PathVariable Long id) {
        interactionService.removeCheckin(id, user);
        return Result.ok();
    }

    @GetMapping("/{id}/checkin")
    public Result<Boolean> hasCheckedIn(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return Result.ok(interactionService.hasCheckedIn(id, user.getId()));
    }

    /** 我的足迹：打卡过的景区（含坐标/封面，供足迹地图使用） */
    @GetMapping("/visits/my")
    public Result<Map<String, Object>> myVisits(@AuthenticationPrincipal User user) {
        return Result.ok(interactionService.myVisits(user));
    }
}
