package com.wenlv.module.trip.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.wenlv.common.BusinessException;
import com.wenlv.module.trip.entity.*;
import com.wenlv.module.trip.mapper.*;
import com.wenlv.module.user.entity.User;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 行程提醒服务：提醒的增删改查、站内通知读取，以及行程创建时的默认出发提醒。
 */
@Service
public class TripReminderService {

    private static final Set<String> TYPES = Set.of("TRIP_START", "ITINERARY", "CUSTOM");

    private final TripReminderMapper reminderMapper;
    private final UserNotificationMapper notificationMapper;
    private final TripMapper tripMapper;

    public TripReminderService(TripReminderMapper reminderMapper,
                               UserNotificationMapper notificationMapper,
                               TripMapper tripMapper) {
        this.reminderMapper = reminderMapper;
        this.notificationMapper = notificationMapper;
        this.tripMapper = tripMapper;
    }

    /** 当前用户的提醒列表，可按状态/类型筛选 */
    public List<TripReminder> listReminders(Long userId, String status, String type) {
        LambdaQueryWrapper<TripReminder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TripReminder::getUserId, userId);
        if (status != null && !status.isBlank()) {
            wrapper.eq(TripReminder::getStatus, status);
        }
        if (type != null && !type.isBlank()) {
            wrapper.eq(TripReminder::getType, type);
        }
        wrapper.orderByAsc(TripReminder::getRemindTime);
        List<TripReminder> list = reminderMapper.selectList(wrapper);
        fillTripTitles(list);
        return list;
    }

    /** 新建提醒 */
    public TripReminder create(User user, TripReminder req) {
        prepare(user, req, true);
        reminderMapper.insert(req);
        return req;
    }

    /** 修改提醒（待提醒或已取消状态可改，保存后重新加入待提醒） */
    public TripReminder update(User user, Long id, TripReminder req) {
        TripReminder existing = getOwned(user, id);
        if ("sent".equals(existing.getStatus())) {
            throw new BusinessException(400, "已触发的提醒不能修改");
        }
        req.setId(id);
        prepare(user, req, false);
        reminderMapper.updateById(req);
        return req;
    }

    /** 重新添加已取消的提醒 */
    public TripReminder reactivate(User user, Long id) {
        TripReminder reminder = getOwned(user, id);
        if (!"cancelled".equals(reminder.getStatus())) {
            throw new BusinessException(400, "只有已取消的提醒可以重新添加");
        }
        if (reminder.getRemindTime() == null || reminder.getRemindTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException(400, "提醒时间已过，请编辑后再添加");
        }
        LambdaUpdateWrapper<TripReminder> uw = new LambdaUpdateWrapper<>();
        uw.eq(TripReminder::getId, id).set(TripReminder::getStatus, "pending");
        reminderMapper.update(null, uw);
        reminder.setStatus("pending");
        return reminder;
    }

    /** 取消提醒 */
    public void cancel(User user, Long id) {
        TripReminder reminder = getOwned(user, id);
        if ("sent".equals(reminder.getStatus())) {
            throw new BusinessException(400, "提醒已触发，无法取消");
        }
        LambdaUpdateWrapper<TripReminder> uw = new LambdaUpdateWrapper<>();
        uw.eq(TripReminder::getId, id).set(TripReminder::getStatus, "cancelled");
        reminderMapper.update(null, uw);
    }

    /** 删除提醒 */
    public void delete(User user, Long id) {
        getOwned(user, id);
        reminderMapper.deleteById(id);
    }

    /** 删除行程时级联清理该行程的提醒 */
    public void deleteByTripId(Long tripId) {
        LambdaQueryWrapper<TripReminder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TripReminder::getTripId, tripId);
        reminderMapper.delete(wrapper);
    }

    /** 通知列表（默认最多 100 条） */
    public List<UserNotification> listNotifications(Long userId, Boolean unreadOnly) {
        LambdaQueryWrapper<UserNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserNotification::getUserId, userId);
        if (Boolean.TRUE.equals(unreadOnly)) {
            wrapper.eq(UserNotification::getReadFlag, 0);
        }
        wrapper.orderByDesc(UserNotification::getCreateTime).last("LIMIT 100");
        List<UserNotification> list = notificationMapper.selectList(wrapper);
        fillNotificationTripTitles(list);
        return list;
    }

    /** 未读通知数 */
    public long unreadCount(Long userId) {
        LambdaQueryWrapper<UserNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserNotification::getUserId, userId).eq(UserNotification::getReadFlag, 0);
        return notificationMapper.selectCount(wrapper);
    }

    /** 待弹窗通知（最多 5 条，避免一次弹出过多） */
    public List<UserNotification> pendingPopups(Long userId) {
        LambdaQueryWrapper<UserNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getPopupFlag, 0)
                .orderByAsc(UserNotification::getCreateTime)
                .last("LIMIT 5");
        List<UserNotification> list = notificationMapper.selectList(wrapper);
        fillNotificationTripTitles(list);
        return list;
    }

    /** 标记通知已弹窗 */
    public void markPopupDone(Long userId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        LambdaUpdateWrapper<UserNotification> uw = new LambdaUpdateWrapper<>();
        uw.eq(UserNotification::getUserId, userId)
                .in(UserNotification::getId, ids)
                .set(UserNotification::getPopupFlag, 1);
        notificationMapper.update(null, uw);
    }

    /** 标记单条通知已读 */
    public void markRead(Long userId, Long id) {
        LambdaUpdateWrapper<UserNotification> uw = new LambdaUpdateWrapper<>();
        uw.eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getId, id)
                .set(UserNotification::getReadFlag, 1)
                .set(UserNotification::getReadTime, LocalDateTime.now());
        notificationMapper.update(null, uw);
    }

    /** 全部标记已读 */
    public void markAllRead(Long userId) {
        LambdaUpdateWrapper<UserNotification> uw = new LambdaUpdateWrapper<>();
        uw.eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getReadFlag, 0)
                .set(UserNotification::getReadFlag, 1)
                .set(UserNotification::getReadTime, LocalDateTime.now());
        notificationMapper.update(null, uw);
    }

    /** 行程创建后自动生成一条“出发前 1 天 08:00”的提醒 */
    public void createDefaultStartReminder(Trip trip) {
        if (trip == null || trip.getStartDate() == null || trip.getCreatorId() == null) {
            return;
        }
        LocalDateTime remindTime = trip.getStartDate().atTime(8, 0).minusDays(1);
        if (remindTime.isBefore(LocalDateTime.now())) {
            return;
        }
        TripReminder reminder = new TripReminder();
        reminder.setTripId(trip.getId());
        reminder.setUserId(trip.getCreatorId());
        reminder.setUserName(trip.getCreatorName());
        reminder.setType("TRIP_START");
        reminder.setTitle("出发提醒：" + trip.getTitle());
        reminder.setContent("您计划的「" + trip.getTitle() + "」将于 " + trip.getStartDate()
                + " 出发，记得检查证件与行李。");
        reminder.setRemindTime(remindTime);
        reminder.setAdvanceMinutes(1440);
        reminder.setStatus("pending");
        reminderMapper.insert(reminder);
    }

    /** 校验并计算提醒时间 */
    private void prepare(User user, TripReminder req, boolean isNew) {
        if (req.getTitle() == null || req.getTitle().isBlank()) {
            throw new BusinessException(400, "提醒标题不能为空");
        }
        String type = req.getType() == null || req.getType().isBlank() ? "CUSTOM" : req.getType();
        if (!TYPES.contains(type)) {
            throw new BusinessException(400, "不支持的提醒类型");
        }
        Trip trip = null;
        if (req.getTripId() != null) {
            trip = tripMapper.selectById(req.getTripId());
            if (trip == null) {
                throw new BusinessException(404, "关联行程不存在");
            }
        }

        LocalDateTime remindTime;
        if ("TRIP_START".equals(type)) {
            if (trip == null || trip.getStartDate() == null) {
                throw new BusinessException(400, "请先为行程设置出发日期");
            }
            int advance = req.getAdvanceMinutes() != null && req.getAdvanceMinutes() > 0
                    ? req.getAdvanceMinutes() : 1440;
            remindTime = trip.getStartDate().atTime(8, 0).minusMinutes(advance);
            req.setAdvanceMinutes(advance);
            req.setTripDay(null);
        } else if ("ITINERARY".equals(type)) {
            if (trip == null || trip.getStartDate() == null) {
                throw new BusinessException(400, "请先为行程设置出发日期");
            }
            if (req.getRemindTime() == null) {
                throw new BusinessException(400, "请选择提醒时间");
            }
            int day = req.getTripDay() != null && req.getTripDay() > 0 ? req.getTripDay() : 1;
            if (trip.getEndDate() != null && trip.getStartDate().plusDays(day - 1).isAfter(trip.getEndDate())) {
                throw new BusinessException(400, "行程天数超出范围");
            }
            LocalTime time = req.getRemindTime().toLocalTime();
            remindTime = trip.getStartDate().plusDays(day - 1).atTime(time);
            req.setTripDay(day);
            req.setAdvanceMinutes(0);
        } else {
            if (req.getRemindTime() == null) {
                throw new BusinessException(400, "请选择提醒时间");
            }
            remindTime = req.getRemindTime();
            req.setTripDay(null);
            req.setAdvanceMinutes(0);
        }

        if (isNew && remindTime.isBefore(LocalDateTime.now())) {
            throw new BusinessException(400, "提醒时间已过，请重新选择");
        }
        req.setType(type);
        req.setRemindTime(remindTime);
        req.setUserId(user.getId());
        req.setUserName(displayName(user));
        req.setStatus("pending");
        req.setCreateTime(null);
        req.setUpdateTime(null);
    }

    private TripReminder getOwned(User user, Long id) {
        TripReminder reminder = reminderMapper.selectById(id);
        if (reminder == null) {
            throw new BusinessException(404, "提醒不存在");
        }
        if (!reminder.getUserId().equals(user.getId())) {
            throw new BusinessException(403, "无权操作该提醒");
        }
        return reminder;
    }

    private String displayName(User user) {
        return user.getNickname() != null && !user.getNickname().isBlank()
                ? user.getNickname() : user.getUsername();
    }

    private void fillTripTitles(List<TripReminder> list) {
        Set<Long> ids = list.stream().map(TripReminder::getTripId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, String> titles = tripMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Trip::getId, t -> t.getTitle() == null ? "" : t.getTitle()));
        list.forEach(item -> item.setTripTitle(titles.get(item.getTripId())));
    }

    private void fillNotificationTripTitles(List<UserNotification> list) {
        Set<Long> ids = list.stream().map(UserNotification::getTripId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, String> titles = tripMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Trip::getId, t -> t.getTitle() == null ? "" : t.getTitle()));
        list.forEach(item -> item.setTripTitle(titles.get(item.getTripId())));
    }
}