package com.wenlv.controller;

import com.wenlv.common.Result;
import com.wenlv.module.trip.entity.*;
import com.wenlv.module.trip.service.TripService;
import com.wenlv.module.user.entity.User;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 行程协作接口。所有身份信息均取自 JWT 解析出的当前登录用户，
 * 前端传入的 userName 一律忽略，杜绝冒名操作。
 */
@RestController
@RequestMapping("/api/v1/trips")
public class TripController {

    private final TripService tripService;

    public TripController(TripService tripService) {
        this.tripService = tripService;
    }

    @PostMapping
    public Result<Trip> create(@AuthenticationPrincipal User user, @RequestBody Trip trip) {
        return Result.ok(tripService.createTrip(trip, user));
    }

    /** 更新行程（标题/城市/出发日期等） */
    @PutMapping("/{id}")
    public Result<Trip> update(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody Trip trip) {
        return Result.ok(tripService.updateTrip(id, trip, user));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return Result.ok(tripService.getTripDetail(id, user));
    }

    @GetMapping("/my")
    public Result<List<Trip>> myTrips(@AuthenticationPrincipal User user) {
        return Result.ok(tripService.myTrips(user));
    }

    @PostMapping("/join")
    public Result<Trip> join(@AuthenticationPrincipal User user, @RequestBody Map<String, String> body) {
        return Result.ok(tripService.joinByCode(body.get("shareCode"), user));
    }

    @PostMapping("/{id}/items")
    public Result<TripItem> addItem(@AuthenticationPrincipal User user,
                                    @PathVariable Long id, @RequestBody TripItem item) {
        item.setTripId(id);
        return Result.ok(tripService.addItem(item, user));
    }

    @PostMapping("/{id}/vote")
    public Result<TripVote> vote(@AuthenticationPrincipal User user,
                                 @PathVariable Long id, @RequestBody TripVote vote) {
        vote.setTripId(id);
        return Result.ok(tripService.vote(vote, user));
    }

    @PostMapping("/{id}/chat")
    public Result<TripChat> chat(@AuthenticationPrincipal User user,
                                 @PathVariable Long id, @RequestBody Map<String, String> body) {
        return Result.ok(tripService.sendChat(id, user, body.get("message")));
    }

    @GetMapping("/{id}/chat")
    public Result<List<TripChat>> chatHistory(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return Result.ok(tripService.getChatHistory(id, user));
    }

    @GetMapping("/{id}/consensus")
    public Result<List<TripItem>> consensus(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return Result.ok(tripService.getConsensusItems(id, user));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@AuthenticationPrincipal User user, @PathVariable Long id) {
        tripService.deleteTrip(id, user);
        return Result.ok(null);
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public Result<Void> deleteItem(@AuthenticationPrincipal User user,
                                   @PathVariable Long id, @PathVariable Long itemId) {
        tripService.deleteItem(id, itemId, user);
        return Result.ok(null);
    }

    @DeleteMapping("/{id}/votes")
    public Result<Void> resetVotes(@AuthenticationPrincipal User user, @PathVariable Long id) {
        tripService.resetVotes(id, user);
        return Result.ok(null);
    }
}
