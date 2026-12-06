package com.wenlv.scheduler;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.wenlv.module.trip.entity.TripReminder;
import com.wenlv.module.trip.entity.UserNotification;
import com.wenlv.module.trip.mapper.TripReminderMapper;
import com.wenlv.module.trip.mapper.UserNotificationMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 行程提醒扫描任务：每分钟检查到点的提醒，生成站内通知供前端轮询展示。
 * 通过“条件更新状态”保证同一条提醒只触发一次通知。
 */
@Component
public class TripReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(TripReminderScheduler.class);

    private final TripReminderMapper reminderMapper;
    private final UserNotificationMapper notificationMapper;

    public TripReminderScheduler(TripReminderMapper reminderMapper,
                                 UserNotificationMapper notificationMapper) {
        this.reminderMapper = reminderMapper;
        this.notificationMapper = notificationMapper;
    }

    /** 每分钟扫描一次到点提醒 */
    @Scheduled(cron = "0 * * * * ?")
    public void scanDueReminders() {
        int sent = dispatchDue(LocalDateTime.now());
        if (sent > 0) {
            log.info("行程提醒触发完成: 新增通知={}", sent);
        }
    }

    /** 触发到点提醒，返回本次生成的通知数（便于测试）。 */
    public int dispatchDue(LocalDateTime now) {
        LambdaQueryWrapper<TripReminder> qw = new LambdaQueryWrapper<>();
        qw.eq(TripReminder::getStatus, "pending")
                .le(TripReminder::getRemindTime, now)
                .orderByAsc(TripReminder::getRemindTime)
                .last("LIMIT 100");
        List<TripReminder> dueList = reminderMapper.selectList(qw);

        int sent = 0;
        for (TripReminder reminder : dueList) {
            // 条件更新：只有仍是 pending 的记录才能被本次触发，避免重复通知
            LambdaUpdateWrapper<TripReminder> uw = new LambdaUpdateWrapper<>();
            uw.eq(TripReminder::getId, reminder.getId())
                    .eq(TripReminder::getStatus, "pending")
                    .set(TripReminder::getStatus, "sent");
            if (reminderMapper.update(null, uw) == 0) {
                continue;
            }

            UserNotification notification = new UserNotification();
            notification.setUserId(reminder.getUserId());
            notification.setReminderId(reminder.getId());
            notification.setType("REMINDER");
            notification.setTitle(reminder.getTitle());
            notification.setContent(reminder.getContent());
            notification.setTripId(reminder.getTripId());
            notification.setReadFlag(0);
            notification.setPopupFlag(0);
            notificationMapper.insert(notification);
            sent++;
        }
        return sent;
    }
}