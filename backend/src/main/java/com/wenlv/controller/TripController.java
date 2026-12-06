package com.wenlv.controller;

import com.wenlv.common.Result;
import com.wenlv.module.trip.entity.*;
import com.wenlv.module.trip.service.TripService;
import com.wenlv.module.user.entity.User;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/trips")
public class TripController {

    private final TripService tripService;

    public TripController(TripService tripService) {
        this.tripService = tripService;
    }

    @PostMapping
    public Result<Trip> create(@RequestBody Trip trip, @AuthenticationPrincipal User user) {
        // 未显式指定创建者时，以当前登录用户为准
        if (user != null) {
            if (trip.getCreatorId() == null || trip.getCreatorId() == 0) {
                trip.setCreatorId(user.getId());
            }
            if (trip.getCreatorName() == null || trip.getCreatorName().isBlank()) {
                trip.setCreatorName(user.getNickname() != null && !user.getNickname().isBlank()
                        ? user.getNickname() : user.getUsername());
            }
        }
        return Result.ok(tripService.createTrip(trip));
    }

    /** 更新行程（标题/城市/出发日期等） */
    @PutMapping("/{id}")
    public Result<Trip> update(@PathVariable Long id, @RequestBody Trip trip) {
        return Result.ok(tripService.updateTrip(id, trip));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(tripService.getTripDetail(id));
    }

    @GetMapping("/my")
    public Result<List<Trip>> myTrips(@RequestParam String userName) {
        return Result.ok(tripService.myTrips(userName));
    }

    @PostMapping("/join")
    public Result<Trip> join(@RequestBody Map<String, String> body) {
        return Result.ok(tripService.joinByCode(body.get("shareCode"), body.get("userName")));
    }

    @PostMapping("/{id}/items")
    public Result<TripItem> addItem(@PathVariable Long id, @RequestBody TripItem item) {
        item.setTripId(id);
        return Result.ok(tripService.addItem(item));
    }

    @PostMapping("/{id}/vote")
    public Result<TripVote> vote(@PathVariable Long id, @RequestBody TripVote vote) {
        vote.setTripId(id);
        return Result.ok(tripService.vote(vote));
    }

    @PostMapping("/{id}/chat")
    public Result<TripChat> chat(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return Result.ok(tripService.sendChat(id, body.get("userName"), body.get("message")));
    }

    @GetMapping("/{id}/chat")
    public Result<List<TripChat>> chatHistory(@PathVariable Long id) {
        return Result.ok(tripService.getChatHistory(id));
    }

    @GetMapping("/{id}/consensus")
    public Result<List<TripItem>> consensus(@PathVariable Long id) {
        return Result.ok(tripService.getConsensusItems(id));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        tripService.deleteTrip(id);
        return Result.ok(null);
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public Result<Void> deleteItem(@PathVariable Long id, @PathVariable Long itemId) {
        tripService.deleteItem(id, itemId);
        return Result.ok(null);
    }

    @DeleteMapping("/{id}/votes")
    public Result<Void> resetVotes(@PathVariable Long id) {
        tripService.resetVotes(id);
        return Result.ok(null);
    }
}
