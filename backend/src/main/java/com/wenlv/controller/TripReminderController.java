package com.wenlv.controller;

import com.wenlv.common.Result;
import com.wenlv.module.trip.entity.TripReminder;
import com.wenlv.module.trip.entity.UserNotification;
import com.wenlv.module.trip.service.TripReminderService;
import com.wenlv.module.user.entity.User;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 行程提醒与站内通知接口。
 */
@RestController
@RequestMapping("/api/v1")
public class TripReminderController {

    private final TripReminderService reminderService;

    public TripReminderController(TripReminderService reminderService) {
        this.reminderService = reminderService;
    }

    // ---------- 行程提醒 ----------

    @GetMapping("/reminders")
    public Result<List<TripReminder>> list(@AuthenticationPrincipal User user,
                                           @RequestParam(required = false) String status,
                                           @RequestParam(required = false) String type) {
        return Result.ok(reminderService.listReminders(user.getId(), status, type));
    }

    @PostMapping("/reminders")
    public Result<TripReminder> create(@AuthenticationPrincipal User user,
                                       @RequestBody TripReminder reminder) {
        return Result.ok(reminderService.create(user, reminder));
    }

    @PutMapping("/reminders/{id}")
    public Result<TripReminder> update(@AuthenticationPrincipal User user, @PathVariable Long id,
                                       @RequestBody TripReminder reminder) {
        return Result.ok(reminderService.update(user, id, reminder));
    }

    @PostMapping("/reminders/{id}/cancel")
    public Result<Void> cancel(@AuthenticationPrincipal User user, @PathVariable Long id) {
        reminderService.cancel(user, id);
        return Result.ok(null);
    }

    @PostMapping("/reminders/{id}/reactivate")
    public Result<TripReminder> reactivate(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return Result.ok(reminderService.reactivate(user, id));
    }

    @DeleteMapping("/reminders/{id}")
    public Result<Void> delete(@AuthenticationPrincipal User user, @PathVariable Long id) {
        reminderService.delete(user, id);
        return Result.ok(null);
    }

    // ---------- 站内通知 ----------

    @GetMapping("/notifications")
    public Result<List<UserNotification>> notifications(@AuthenticationPrincipal User user,
                                                        @RequestParam(required = false) Boolean unreadOnly) {
        return Result.ok(reminderService.listNotifications(user.getId(), unreadOnly));
    }

    @GetMapping("/notifications/unread-count")
    public Result<Long> unreadCount(@AuthenticationPrincipal User user) {
        return Result.ok(reminderService.unreadCount(user.getId()));
    }

    @GetMapping("/notifications/pending")
    public Result<List<UserNotification>> pendingPopups(@AuthenticationPrincipal User user) {
        return Result.ok(reminderService.pendingPopups(user.getId()));
    }

    @PostMapping("/notifications/popup-done")
    public Result<Void> popupDone(@AuthenticationPrincipal User user, @RequestBody List<Long> ids) {
        reminderService.markPopupDone(user.getId(), ids);
        return Result.ok(null);
    }

    @PostMapping("/notifications/{id}/read")
    public Result<Void> read(@AuthenticationPrincipal User user, @PathVariable Long id) {
        reminderService.markRead(user.getId(), id);
        return Result.ok(null);
    }

    @PostMapping("/notifications/read-all")
    public Result<Void> readAll(@AuthenticationPrincipal User user) {
        reminderService.markAllRead(user.getId());
        return Result.ok(null);
    }
}