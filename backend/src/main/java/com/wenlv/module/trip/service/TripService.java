package com.wenlv.module.trip.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wenlv.common.BusinessException;
import com.wenlv.module.trip.entity.*;
import com.wenlv.module.trip.mapper.*;
import com.wenlv.module.trip.service.TripReminderService;
import com.wenlv.module.trip.ws.TripRealtimeHandler;
import com.wenlv.module.user.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 行程协作服务。
 *
 * <p>安全约定：所有涉及“我是谁”的操作（加入/发言/投票/提议）一律以服务端
 * 当前登录用户（{@link User}）为准，绝不信任前端传入的 userName；删除行程、
 * 重置投票等管理动作仅限行程创建者或 ADMIN。
 */
@Service
@DS("tourism")
public class TripService {

    private final TripMapper tripMapper;
    private final TripMemberMapper memberMapper;
    private final TripItemMapper itemMapper;
    private final TripVoteMapper voteMapper;
    private final TripChatMapper chatMapper;
    private final TripRealtimeHandler realtime;
    private final TripReminderService reminderService;

    public TripService(TripMapper tripMapper, TripMemberMapper memberMapper,
                       TripItemMapper itemMapper, TripVoteMapper voteMapper,
                       TripChatMapper chatMapper, TripRealtimeHandler realtime,
                       TripReminderService reminderService) {
        this.tripMapper = tripMapper;
        this.memberMapper = memberMapper;
        this.itemMapper = itemMapper;
        this.voteMapper = voteMapper;
        this.chatMapper = chatMapper;
        this.realtime = realtime;
        this.reminderService = reminderService;
    }

    private String displayName(User user) {
        return user.getNickname() != null && !user.getNickname().isBlank()
                ? user.getNickname() : user.getUsername();
    }

    private boolean isAdmin(User user) {
        return user.getRoles() != null && user.getRoles().contains("ADMIN");
    }

    private Trip requireTrip(Long tripId) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) throw new BusinessException(404, "行程不存在");
        return trip;
    }

    /** 校验当前用户是行程成员（创建者天然是成员），否则 403 */
    private void requireMember(Trip trip, User user) {
        LambdaQueryWrapper<TripMember> mw = new LambdaQueryWrapper<>();
        mw.eq(TripMember::getTripId, trip.getId()).and(w -> w
                .eq(TripMember::getUserId, user.getId())
                .or().eq(TripMember::getUserName, displayName(user)));
        if (memberMapper.selectCount(mw) == 0 && !isAdmin(user)) {
            throw new BusinessException(403, "你不在该行程的成员列表中");
        }
    }

    /** 校验当前用户是行程创建者（或 ADMIN），否则 403 */
    private void requireCreator(Trip trip, User user) {
        boolean creator = user.getId() != null && user.getId().equals(trip.getCreatorId());
        if (!creator && !isAdmin(user)) {
            throw new BusinessException(403, "仅行程创建者可以执行该操作");
        }
    }

    /** 创建行程（创建者自动加入成员，并生成出发提醒） */
    @Transactional(rollbackFor = Exception.class)
    public Trip createTrip(Trip trip, User creator) {
        if (trip.getTitle() == null || trip.getTitle().isBlank())
            throw new BusinessException(400, "行程标题不能为空");
        trip.setCreatorId(creator.getId());
        trip.setCreatorName(displayName(creator));
        trip.setShareCode(generateShareCode());
        trip.setStatus("planning");
        trip.setMaxMembers(trip.getMaxMembers() != null ? trip.getMaxMembers() : 10);
        trip.setDeleted(0);
        if (trip.getCreateTime() == null) trip.setCreateTime(java.time.LocalDateTime.now());
        trip.setUpdateTime(java.time.LocalDateTime.now());
        tripMapper.insert(trip);

        TripMember member = new TripMember();
        member.setTripId(trip.getId());
        member.setUserId(creator.getId());
        member.setUserName(displayName(creator));
        member.setRole("creator");
        memberMapper.insert(member);

        // 填了出发日期时，自动生成一条出发前 1 天的提醒
        reminderService.createDefaultStartReminder(trip);
        realtime.publish(trip.getId(), "trip");
        return trip;
    }

    /** 更新行程基础信息（标题/城市/起止日期）；填了出发日期即自动生成出发提醒 + 按已有规划同步每日行程提醒 */
    @Transactional(rollbackFor = Exception.class)
    public Trip updateTrip(Long tripId, Trip patch, User user) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) throw new BusinessException(404, "行程不存在");
        boolean hadStart = trip.getStartDate() != null;
        LocalDate oldStart = trip.getStartDate();
        if (patch.getTitle() != null && !patch.getTitle().isBlank()) trip.setTitle(patch.getTitle());
        if (patch.getCity() != null && !patch.getCity().isBlank()) trip.setCity(patch.getCity());
        if (patch.getStartDate() != null) trip.setStartDate(patch.getStartDate());
        if (patch.getEndDate() != null) trip.setEndDate(patch.getEndDate());
        // AI 规划原文：协作页「AI 重新规划」生成后保存，行程地图按其「地图点」解析
        if (patch.getPlanMarkdown() != null && !patch.getPlanMarkdown().isBlank()) trip.setPlanMarkdown(patch.getPlanMarkdown());
        tripMapper.updateById(trip);
        boolean startChanged = trip.getStartDate() != null && (!hadStart || !trip.getStartDate().equals(oldStart));
        if (startChanged) {
            // 填了/改了出发日期 → 自动同步提醒：出发提醒（缺失补建、pending 重算时间）+ 已有规划的每日行程提醒
            // （无规划文本时每日部分安全跳过，仅保证出发提醒）
            reminderService.syncRemindersFromPlan(user, tripId);
        }
        realtime.publish(tripId, "trip");
        return trip;
    }

    /** 通过分享码加入行程（上限校验 + 身份绑定当前登录用户） */
    @Transactional(rollbackFor = Exception.class)
    public Trip joinByCode(String shareCode, User user) {
        LambdaQueryWrapper<Trip> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Trip::getShareCode, shareCode);
        Trip trip = tripMapper.selectOne(wrapper);
        if (trip == null) throw new BusinessException(404, "分享码无效");

        LambdaQueryWrapper<TripMember> mw = new LambdaQueryWrapper<>();
        mw.eq(TripMember::getTripId, trip.getId()).and(w -> w
                .eq(TripMember::getUserId, user.getId())
                .or().eq(TripMember::getUserName, displayName(user)));
        if (memberMapper.selectCount(mw) == 0) {
            long count = memberMapper.selectCount(new LambdaQueryWrapper<TripMember>()
                    .eq(TripMember::getTripId, trip.getId()));
            if (trip.getMaxMembers() != null && count >= trip.getMaxMembers()) {
                throw new BusinessException(400, "行程成员已满（上限 " + trip.getMaxMembers() + " 人）");
            }
            TripMember member = new TripMember();
            member.setTripId(trip.getId());
            member.setUserId(user.getId());
            member.setUserName(displayName(user));
            member.setRole("member");
            memberMapper.insert(member);
        }
        realtime.publish(trip.getId(), "members");
        return trip;
    }

    /** 获取行程详情（含成员、项目、投票） */
    public Map<String, Object> getTripDetail(Long tripId, User user) {
        Trip trip = requireTrip(tripId);
        requireMember(trip, user);

        LambdaQueryWrapper<TripMember> mw = new LambdaQueryWrapper<>();
        mw.eq(TripMember::getTripId, tripId).orderByAsc(TripMember::getJoinedTime);
        List<TripMember> members = memberMapper.selectList(mw);

        LambdaQueryWrapper<TripItem> iw = new LambdaQueryWrapper<>();
        iw.eq(TripItem::getTripId, tripId).orderByAsc(TripItem::getDay).orderByAsc(TripItem::getOrderSeq);
        List<TripItem> items = itemMapper.selectList(iw);

        LambdaQueryWrapper<TripVote> vw = new LambdaQueryWrapper<>();
        vw.eq(TripVote::getTripId, tripId);
        List<TripVote> votes = voteMapper.selectList(vw);

        // 统计每个item的投票
        Map<Long, Map<String, Object>> voteStats = new HashMap<>();
        for (TripItem item : items) {
            Map<String, Object> stat = new HashMap<>();
            stat.put("up", votes.stream().filter(v -> v.getItemId().equals(item.getId()) && "up".equals(v.getVoteType())).count());
            stat.put("down", votes.stream().filter(v -> v.getItemId().equals(item.getId()) && "down".equals(v.getVoteType())).count());
            stat.put("voters", votes.stream().filter(v -> v.getItemId().equals(item.getId())).map(TripVote::getUserName).collect(Collectors.toList()));
            voteStats.put(item.getId(), stat);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("trip", trip);
        result.put("members", members);
        result.put("items", items);
        result.put("voteStats", voteStats);
        return result;
    }

    /** 添加候选安排（提议者固定为当前登录用户） */
    @Transactional(rollbackFor = Exception.class)
    public TripItem addItem(TripItem item, User user) {
        requireMember(requireTrip(item.getTripId()), user);
        if (item.getName() == null || item.getName().isBlank()) throw new BusinessException(400, "景点名称不能为空");
        item.setDay(item.getDay() != null ? item.getDay() : 1);
        item.setOrderSeq(item.getOrderSeq() != null ? item.getOrderSeq() : 0);
        item.setCategory(item.getCategory() != null ? item.getCategory() : "attraction");
        item.setProposedBy(displayName(user));
        itemMapper.insert(item);
        realtime.publish(item.getTripId(), "items");
        return item;
    }

    /** 投票（投票人固定为当前登录用户，tripId 与 item 归属强校验） */
    @Transactional(rollbackFor = Exception.class)
    public TripVote vote(TripVote vote, User user) {
        requireTrip(vote.getTripId());
        TripItem item = itemMapper.selectById(vote.getItemId());
        if (item == null || !item.getTripId().equals(vote.getTripId())) {
            throw new BusinessException(400, "该安排不属于当前行程");
        }
        String voter = displayName(user);
        LambdaQueryWrapper<TripVote> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TripVote::getItemId, vote.getItemId()).eq(TripVote::getUserName, voter);
        TripVote existing = voteMapper.selectOne(wrapper);
        if (existing != null) {
            existing.setVoteType(vote.getVoteType() != null ? vote.getVoteType() : "up");
            existing.setComment(vote.getComment());
            voteMapper.updateById(existing);
            realtime.publish(vote.getTripId(), "votes");
            return existing;
        }
        vote.setUserName(voter);
        vote.setVoteType(vote.getVoteType() != null ? vote.getVoteType() : "up");
        voteMapper.insert(vote);
        realtime.publish(vote.getTripId(), "votes");
        return vote;
    }

    /** 发送协作聊天消息（发言人固定为当前登录用户） */
    public TripChat sendChat(Long tripId, User user, String message) {
        requireMember(requireTrip(tripId), user);
        if (message == null || message.isBlank()) throw new BusinessException(400, "消息不能为空");
        TripChat chat = new TripChat();
        chat.setTripId(tripId);
        chat.setUserName(displayName(user));
        chat.setMessage(message);
        chatMapper.insert(chat);
        realtime.publish(tripId, "chat");
        return chat;
    }

    /** 获取聊天记录 */
    public List<TripChat> getChatHistory(Long tripId, User user) {
        requireMember(requireTrip(tripId), user);
        LambdaQueryWrapper<TripChat> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TripChat::getTripId, tripId).orderByAsc(TripChat::getCreateTime);
        return chatMapper.selectList(wrapper);
    }

    /** 求交集推荐：找出所有成员都投了up的景点 */
    public List<TripItem> getConsensusItems(Long tripId, User user) {
        requireMember(requireTrip(tripId), user);
        LambdaQueryWrapper<TripMember> mw = new LambdaQueryWrapper<>();
        mw.eq(TripMember::getTripId, tripId);
        long memberCount = memberMapper.selectCount(mw);

        LambdaQueryWrapper<TripItem> iw = new LambdaQueryWrapper<>();
        iw.eq(TripItem::getTripId, tripId);
        List<TripItem> items = itemMapper.selectList(iw);

        LambdaQueryWrapper<TripVote> vw = new LambdaQueryWrapper<>();
        vw.eq(TripVote::getTripId, tripId).eq(TripVote::getVoteType, "up");
        List<TripVote> upVotes = voteMapper.selectList(vw);

        // 每个item的up票数 == 成员数 → 共识
        Map<Long, Long> upCount = upVotes.stream().collect(Collectors.groupingBy(TripVote::getItemId, Collectors.counting()));

        return items.stream()
                .filter(item -> upCount.getOrDefault(item.getId(), 0L) >= memberCount)
                .sorted(Comparator.comparing(TripItem::getDay).thenComparing(TripItem::getOrderSeq))
                .collect(Collectors.toList());
    }

    /** 删除行程（级联清成员/景点/投票/聊天/提醒），仅创建者或 ADMIN */
    @Transactional(rollbackFor = Exception.class)
    public void deleteTrip(Long tripId, User user) {
        requireCreator(requireTrip(tripId), user);
        LambdaQueryWrapper<TripMember> mw = new LambdaQueryWrapper<>();
        mw.eq(TripMember::getTripId, tripId);
        memberMapper.delete(mw);

        LambdaQueryWrapper<TripItem> iw = new LambdaQueryWrapper<>();
        iw.eq(TripItem::getTripId, tripId);
        itemMapper.delete(iw);

        LambdaQueryWrapper<TripVote> vw = new LambdaQueryWrapper<>();
        vw.eq(TripVote::getTripId, tripId);
        voteMapper.delete(vw);

        LambdaQueryWrapper<TripChat> cw = new LambdaQueryWrapper<>();
        cw.eq(TripChat::getTripId, tripId);
        chatMapper.delete(cw);

        reminderService.deleteByTripId(tripId);
        tripMapper.deleteById(tripId);
        realtime.publish(tripId, "trip");
    }

    /** 删除候选安排（级联清其投票）：须为提议者 / 创建者 / ADMIN，且 item 必须属于该行程 */
    @Transactional(rollbackFor = Exception.class)
    public void deleteItem(Long tripId, Long itemId, User user) {
        Trip trip = requireTrip(tripId);
        TripItem item = itemMapper.selectById(itemId);
        if (item == null || !tripId.equals(item.getTripId())) {
            throw new BusinessException(404, "该安排不存在或不属于当前行程");
        }
        boolean allowed = isAdmin(user)
                || (user.getId() != null && user.getId().equals(trip.getCreatorId()))
                || (item.getProposedBy() != null && item.getProposedBy().equals(displayName(user)));
        if (!allowed) throw new BusinessException(403, "仅提议者或行程创建者可以删除该安排");

        LambdaQueryWrapper<TripVote> vw = new LambdaQueryWrapper<>();
        vw.eq(TripVote::getItemId, itemId);
        voteMapper.delete(vw);
        itemMapper.deleteById(itemId);
        realtime.publish(tripId, "items");
    }

    /** 重置投票：清空某行程的全部投票记录，仅创建者或 ADMIN */
    @Transactional(rollbackFor = Exception.class)
    public void resetVotes(Long tripId, User user) {
        requireCreator(requireTrip(tripId), user);
        LambdaQueryWrapper<TripVote> vw = new LambdaQueryWrapper<>();
        vw.eq(TripVote::getTripId, tripId);
        voteMapper.delete(vw);
        realtime.publish(tripId, "votes");
    }

    /** 列出当前用户参与的行程（按 userId 匹配，兼容历史 userName 数据） */
    public List<Trip> myTrips(User user) {
        LambdaQueryWrapper<TripMember> mw = new LambdaQueryWrapper<>();
        mw.eq(TripMember::getUserId, user.getId());
        List<TripMember> memberships = memberMapper.selectList(mw);
        // 兼容历史数据：早期成员记录未写 userId，按昵称再补一轮
        LambdaQueryWrapper<TripMember> nw = new LambdaQueryWrapper<>();
        nw.eq(TripMember::getUserName, displayName(user)).isNull(TripMember::getUserId);
        memberships.addAll(memberMapper.selectList(nw));

        List<Long> tripIds = memberships.stream().map(TripMember::getTripId).distinct().collect(Collectors.toList());
        if (tripIds.isEmpty()) return Collections.emptyList();
        LambdaQueryWrapper<Trip> tw = new LambdaQueryWrapper<>();
        tw.in(Trip::getId, tripIds).orderByDesc(Trip::getCreateTime);
        return tripMapper.selectList(tw);
    }

    private String generateShareCode() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}
