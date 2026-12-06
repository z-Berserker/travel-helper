package com.wenlv.module.trip.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wenlv.common.BusinessException;
import com.wenlv.module.trip.entity.*;
import com.wenlv.module.trip.mapper.*;
import com.wenlv.module.trip.ws.TripRealtimeHandler;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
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

    /** 创建行程 */
    public Trip createTrip(Trip trip) {
        if (trip.getTitle() == null || trip.getTitle().isBlank())
            throw new BusinessException(400, "行程标题不能为空");
        // creator_id是NOT NULL，如果前端没传或传0，默认设为1(admin)
        if (trip.getCreatorId() == null || trip.getCreatorId() == 0) {
            trip.setCreatorId(1L);
        }
        trip.setShareCode(generateShareCode());
        trip.setStatus("planning");
        trip.setMaxMembers(trip.getMaxMembers() != null ? trip.getMaxMembers() : 10);
        trip.setDeleted(0);
        tripMapper.insert(trip);

        // 创建者自动加入成员
        if (trip.getCreatorName() != null) {
            TripMember member = new TripMember();
            member.setTripId(trip.getId());
            member.setUserId(trip.getCreatorId());
            member.setUserName(trip.getCreatorName());
            member.setRole("creator");
            memberMapper.insert(member);
        }
        // 填了出发日期时，自动生成一条出发前 1 天的提醒
        reminderService.createDefaultStartReminder(trip);
        return trip;
    }

    /** 更新行程基础信息（标题/城市/起止日期）；出发日期首次补填时自动生成出发提醒 */
    public Trip updateTrip(Long tripId, Trip patch) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) throw new BusinessException(404, "行程不存在");
        boolean hadStart = trip.getStartDate() != null;
        if (patch.getTitle() != null && !patch.getTitle().isBlank()) trip.setTitle(patch.getTitle());
        if (patch.getCity() != null && !patch.getCity().isBlank()) trip.setCity(patch.getCity());
        if (patch.getStartDate() != null) trip.setStartDate(patch.getStartDate());
        if (patch.getEndDate() != null) trip.setEndDate(patch.getEndDate());
        tripMapper.updateById(trip);
        // 之前没填出发日期、这次补填了 → 自动生成出发前 1 天的提醒
        if (!hadStart && trip.getStartDate() != null) {
            reminderService.createDefaultStartReminder(trip);
        }
        realtime.publish(tripId, "trip");
        return trip;
    }

    /** 通过分享码加入行程 */
    public Trip joinByCode(String shareCode, String userName) {
        LambdaQueryWrapper<Trip> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Trip::getShareCode, shareCode);
        Trip trip = tripMapper.selectOne(wrapper);
        if (trip == null) throw new BusinessException(404, "分享码无效");

        // 检查是否已加入
        LambdaQueryWrapper<TripMember> mw = new LambdaQueryWrapper<>();
        mw.eq(TripMember::getTripId, trip.getId()).eq(TripMember::getUserName, userName);
        if (memberMapper.selectCount(mw) == 0) {
            TripMember member = new TripMember();
            member.setTripId(trip.getId());
            member.setUserName(userName);
            member.setRole("member");
            memberMapper.insert(member);
        }
        realtime.publish(trip.getId(), "members");
        return trip;
    }

    /** 获取行程详情（含成员、项目、投票） */
    public Map<String, Object> getTripDetail(Long tripId) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) throw new BusinessException(404, "行程不存在");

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

    /** 添加候选景点 */
    public TripItem addItem(TripItem item) {
        if (item.getTripId() == null) throw new BusinessException(400, "行程ID不能为空");
        if (item.getName() == null) throw new BusinessException(400, "景点名称不能为空");
        item.setDay(item.getDay() != null ? item.getDay() : 1);
        item.setOrderSeq(item.getOrderSeq() != null ? item.getOrderSeq() : 0);
        item.setCategory(item.getCategory() != null ? item.getCategory() : "attraction");
        itemMapper.insert(item);
        realtime.publish(item.getTripId(), "items");
        return item;
    }

    /** 投票 */
    public TripVote vote(TripVote vote) {
        LambdaQueryWrapper<TripVote> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TripVote::getItemId, vote.getItemId()).eq(TripVote::getUserName, vote.getUserName());
        TripVote existing = voteMapper.selectOne(wrapper);
        if (existing != null) {
            existing.setVoteType(vote.getVoteType());
            existing.setComment(vote.getComment());
            voteMapper.updateById(existing);
            realtime.publish(vote.getTripId(), "votes");
            return existing;
        }
        vote.setVoteType(vote.getVoteType() != null ? vote.getVoteType() : "up");
        voteMapper.insert(vote);
        realtime.publish(vote.getTripId(), "votes");
        return vote;
    }

    /** 发送聊天消息 */
    public TripChat sendChat(Long tripId, String userName, String message) {
        TripChat chat = new TripChat();
        chat.setTripId(tripId);
        chat.setUserName(userName);
        chat.setMessage(message);
        chatMapper.insert(chat);
        realtime.publish(tripId, "chat");
        return chat;
    }

    /** 获取聊天记录 */
    public List<TripChat> getChatHistory(Long tripId) {
        LambdaQueryWrapper<TripChat> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TripChat::getTripId, tripId).orderByAsc(TripChat::getCreateTime);
        return chatMapper.selectList(wrapper);
    }

    /** 求交集推荐：找出所有成员都投了up的景点 */
    public List<TripItem> getConsensusItems(Long tripId) {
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

    /** 删除行程（级联清成员/景点/投票/聊天/提醒） */
    public void deleteTrip(Long tripId) {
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

        tripMapper.deleteById(tripId);
        realtime.publish(tripId, "trip");
    }

    /** 删除候选景点（级联清其投票） */
    public void deleteItem(Long tripId, Long itemId) {
        LambdaQueryWrapper<TripVote> vw = new LambdaQueryWrapper<>();
        vw.eq(TripVote::getItemId, itemId);
        voteMapper.delete(vw);
        itemMapper.deleteById(itemId);
        realtime.publish(tripId, "items");
    }

    /** 重置投票：清空某行程的全部投票记录 */
    public void resetVotes(Long tripId) {
        LambdaQueryWrapper<TripVote> vw = new LambdaQueryWrapper<>();
        vw.eq(TripVote::getTripId, tripId);
        voteMapper.delete(vw);
        realtime.publish(tripId, "votes");
    }

    /** 列出用户参与的行程 */
    public List<Trip> myTrips(String userName) {
        LambdaQueryWrapper<TripMember> mw = new LambdaQueryWrapper<>();
        mw.eq(TripMember::getUserName, userName);
        List<TripMember> memberships = memberMapper.selectList(mw);
        if (memberships.isEmpty()) return Collections.emptyList();

        List<Long> tripIds = memberships.stream().map(TripMember::getTripId).distinct().collect(Collectors.toList());
        LambdaQueryWrapper<Trip> tw = new LambdaQueryWrapper<>();
        tw.in(Trip::getId, tripIds).orderByDesc(Trip::getCreateTime);
        return tripMapper.selectList(tw);
    }

    private String generateShareCode() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}
