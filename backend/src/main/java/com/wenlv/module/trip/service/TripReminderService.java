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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 行程提醒服务：提醒的增删改查、站内通知读取，以及行程创建时的默认出发提醒。
 */
@Service
public class TripReminderService {

    private static final Set<String> TYPES = Set.of("TRIP_START", "ITINERARY", "CUSTOM");

    /** AI 规划文本中的天标题：### 第1天：主题（也兼容 #### 级别） */
    private static final Pattern DAY_HEADING = Pattern.compile("^#{2,4}\\s*第(\\d+)天\\s*[:：]\\s*(.*)$");
    /** 顶级章节（## 一、…）结束当前天的采集；"### 第N天"已被上一个模式优先处理 */
    private static final Pattern TOP_HEADING = Pattern.compile("^#{1,2}\\s+");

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

    /**
     * 【AI 重新规划完成后同步行程提醒】
     * 1) 解析 planMarkdown 的「### 第N天：主题」标题与该天时间轴表格的「安排」列，形成每日摘要；
     * 2) 幂等对齐当前用户的 ITINERARY 提醒（出发日第 N 天 08:00）：已有则更新标题/内容/时间，
     *    缺失则新增，规划天数缩水时删除多余条目（仅 pending）；
     * 3) 出发提醒（TRIP_START）缺失时自动补建。
     * 行程未设置出发日期时跳过（提醒时间无法计算）。
     */
    public Map<String, Object> syncRemindersFromPlan(User user, Long tripId) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) {
            throw new BusinessException(404, "行程不存在");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("created", 0);
        result.put("updated", 0);
        result.put("removed", 0);
        if (trip.getStartDate() == null) {
            result.put("skipped", "行程未设置出发日期，提醒时间无法计算——先在协作页补填出发日期");
            return result;
        }
        // 出发提醒先行保证（无论是否有规划文本）：缺失补建、pending 的时间按最新出发日期重算
        ensureStartReminder(trip, user);

        Map<Integer, String[]> dayPlan = parsePlanDays(trip.getPlanMarkdown());
        if (dayPlan.isEmpty()) {
            result.put("skipped", "规划文本中没有可识别的分日行程（### 第N天：主题）");
            return result;
        }

        List<TripReminder> existing = reminderMapper.selectList(new LambdaQueryWrapper<TripReminder>()
                .eq(TripReminder::getUserId, user.getId())
                .eq(TripReminder::getTripId, tripId)
                .eq(TripReminder::getType, "ITINERARY"));
        Map<Integer, TripReminder> byDay = existing.stream()
                .filter(r -> r.getTripDay() != null)
                .collect(Collectors.toMap(TripReminder::getTripDay, r -> r, (a, b) -> a));

        int created = 0;
        int updated = 0;
        LocalDateTime now = LocalDateTime.now();
        for (Map.Entry<Integer, String[]> e : dayPlan.entrySet()) {
            int day = e.getKey();
            String dayTitle = e.getValue()[0];
            String summary = e.getValue()[1];
            LocalDateTime remindTime = trip.getStartDate().plusDays(day - 1L).atTime(8, 0);
            if (remindTime.isBefore(now)) {
                continue; // 已出发/已过去的天不再生成或刷新
            }
            String rTitle = "第" + day + "天行程提醒：" + (dayTitle.isBlank() ? trip.getTitle() : dayTitle);
            String content = "今天行程：" + (summary.isBlank() ? dayTitle : summary);
            TripReminder old = byDay.get(day);
            if (old != null) {
                if ("pending".equals(old.getStatus())) {
                    LambdaUpdateWrapper<TripReminder> uw = new LambdaUpdateWrapper<>();
                    uw.eq(TripReminder::getId, old.getId())
                            .set(TripReminder::getTitle, rTitle)
                            .set(TripReminder::getContent, content)
                            .set(TripReminder::getRemindTime, remindTime);
                    reminderMapper.update(null, uw);
                    updated++;
                }
            } else {
                TripReminder r = new TripReminder();
                r.setTripId(tripId);
                r.setUserId(user.getId());
                r.setUserName(displayName(user));
                r.setType("ITINERARY");
                r.setTripDay(day);
                r.setTitle(rTitle);
                r.setContent(content);
                r.setRemindTime(remindTime);
                r.setAdvanceMinutes(0);
                r.setStatus("pending");
                reminderMapper.insert(r);
                created++;
            }
        }

        int removed = 0;
        for (TripReminder r : byDay.values()) {
            if (r.getTripDay() != null && !dayPlan.containsKey(r.getTripDay())
                    && "pending".equals(r.getStatus())) {
                reminderMapper.deleteById(r.getId());
                removed++;
            }
        }

        result.put("created", created);
        result.put("updated", updated);
        result.put("removed", removed);
        return result;
    }

    /**
     * 保证该行程的出发提醒（TRIP_START）：缺失或已取消时补建；存在 pending 的按最新出发日期重算提醒时间
     * （出发前 1 天 08:00 已过则不建、不重算）。
     */
    private void ensureStartReminder(Trip trip, User user) {
        List<TripReminder> starts = reminderMapper.selectList(new LambdaQueryWrapper<TripReminder>()
                .eq(TripReminder::getUserId, user.getId())
                .eq(TripReminder::getTripId, trip.getId())
                .eq(TripReminder::getType, "TRIP_START"));
        LocalDateTime expect = trip.getStartDate().atTime(8, 0).minusDays(1);
        if (expect.isBefore(LocalDateTime.now())) {
            return;
        }
        TripReminder pending = starts.stream()
                .filter(r -> "pending".equals(r.getStatus()))
                .findFirst().orElse(null);
        if (pending != null) {
            if (!expect.equals(pending.getRemindTime())) {
                LambdaUpdateWrapper<TripReminder> uw = new LambdaUpdateWrapper<>();
                uw.eq(TripReminder::getId, pending.getId()).set(TripReminder::getRemindTime, expect);
                reminderMapper.update(null, uw);
            }
            return;
        }
        TripReminder r = new TripReminder();
        r.setTripId(trip.getId());
        r.setUserId(user.getId());
        r.setUserName(displayName(user));
        r.setType("TRIP_START");
        r.setTitle("出发提醒：" + trip.getTitle());
        r.setContent("您计划的「" + trip.getTitle() + "」将于 " + trip.getStartDate()
                + " 出发，记得检查证件与行李。");
        r.setRemindTime(expect);
        r.setAdvanceMinutes(1440);
        r.setStatus("pending");
        reminderMapper.insert(r);
    }

    /**
     * 解析 AI 规划文本：按「### 第N天：主题」切天，天内时间轴表格取「安排」列（去括号，最多 3 条）。
     * 返回 day -> [天主题, 当天安排摘要]。
     */
    private Map<Integer, String[]> parsePlanDays(String md) {
        Map<Integer, String[]> days = new TreeMap<>();
        if (md == null || md.isBlank()) {
            return days;
        }
        Integer cur = null;
        String curTitle = "";
        List<String> arrangements = new ArrayList<>();
        for (String raw : md.split("\\r?\\n")) {
            String line = raw.trim();
            Matcher dayMatcher = DAY_HEADING.matcher(line);
            if (dayMatcher.matches()) {
                if (cur != null) {
                    days.put(cur, new String[]{curTitle, joinSummary(arrangements)});
                }
                cur = Integer.parseInt(dayMatcher.group(1));
                curTitle = dayMatcher.group(2).trim();
                arrangements = new ArrayList<>();
                continue;
            }
            if (cur != null && !line.startsWith("###") && TOP_HEADING.matcher(line).matches()) {
                days.put(cur, new String[]{curTitle, joinSummary(arrangements)});
                cur = null;
                continue;
            }
            if (cur != null && line.startsWith("|") && line.endsWith("|")) {
                String[] cells = line.split("\\|");
                if (cells.length >= 3) {
                    String plan = cells[2].trim();
                    if (plan.isEmpty() || plan.contains("--") || "安排".equals(plan) || "时间".equals(plan)) {
                        continue;
                    }
                    String clean = plan.replaceAll("（[^）]*）|\\([^)]*\\)", "").trim();
                    if (!clean.isEmpty()) {
                        arrangements.add(clean);
                    }
                }
            }
        }
        if (cur != null) {
            days.put(cur, new String[]{curTitle, joinSummary(arrangements)});
        }
        return days;
    }

    /** 摘要拼接：取前 3 条安排，超长截断到 90 字符 */
    private String joinSummary(List<String> arrangements) {
        if (arrangements.isEmpty()) {
            return "";
        }
        String summary = String.join("、", arrangements.stream().limit(3).collect(Collectors.toList()));
        if (summary.length() > 90) {
            summary = summary.substring(0, 89) + "…";
        }
        return summary;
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