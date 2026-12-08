package com.wenlv.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wenlv.ai.client.LlmClient;
import com.wenlv.ai.client.LlmMessage;
import com.wenlv.ai.client.LlmResult;
import com.wenlv.ai.dto.ChatRequest;
import com.wenlv.ai.dto.ChatResponse;
import com.wenlv.ai.entity.AiMessage;
import com.wenlv.ai.entity.AiSession;
import com.wenlv.ai.mapper.AiMessageMapper;
import com.wenlv.ai.mapper.AiSessionMapper;
import com.wenlv.ai.prompt.SystemPrompts;
import com.wenlv.audit.ContentAuditService;
import com.wenlv.common.BusinessException;
import com.wenlv.module.hotel.entity.Hotel;
import com.wenlv.module.hotel.service.HotelService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 【LLM接入-业务编排】会话管理、提示词拼装、降级与落库。
 */
@Service
public class AiChatService {

    private static final String DEGRADED_ANSWER =
            "AI 伴游尚未配置：请在 application-local.yml 中填写 llm.api-key 与 llm.base-url 后重启服务。"
                    + "当前为本地降级回答，景区数据仍可正常浏览。";

    private final AiSessionMapper sessionMapper;
    private final AiMessageMapper messageMapper;
    private final LlmClient llmClient;
    private final ContentAuditService contentAuditService;
    private final HotelService hotelService;
    private final ObjectMapper objectMapper;

    public AiChatService(AiSessionMapper sessionMapper,
                         AiMessageMapper messageMapper,
                         LlmClient llmClient,
                         ContentAuditService contentAuditService,
                         HotelService hotelService,
                         ObjectMapper objectMapper) {
        this.sessionMapper = sessionMapper;
        this.messageMapper = messageMapper;
        this.llmClient = llmClient;
        this.contentAuditService = contentAuditService;
        this.hotelService = hotelService;
        this.objectMapper = objectMapper;
    }

    public ChatResponse chat(Long userId, ChatRequest request) {
        checkText(request.message());
        AiSession session = resolveSession(userId, request.sessionId(), request.message());
        List<LlmMessage> history = loadHistory(session.getId(), 10);
        saveMessage(session.getId(), "user", request.message(), null, null);
        String hotelJson = tryHotelIntent(request.message());
        if (hotelJson != null) {
            saveMessage(session.getId(), "assistant", hotelJson, null, "hotel-recommend");
            touchSession(session);
            return new ChatResponse(session.getId(), hotelJson, false, "hotel-recommend");
        }
        if (!llmClient.isConfigured()) {
            saveMessage(session.getId(), "assistant", DEGRADED_ANSWER, null, "not-configured");
            touchSession(session);
            return new ChatResponse(session.getId(), DEGRADED_ANSWER, true, "not-configured");
        }
        List<LlmMessage> messages = buildMessages(history, request.message());
        LlmResult result = llmClient.chat(messages);
        saveMessage(session.getId(), "assistant", result.content(), result.tokens(), llmClient.model());
        touchSession(session);
        return new ChatResponse(session.getId(), result.content(), false, llmClient.model());
    }

    public ChatResponse stream(Long userId, ChatRequest request, Consumer<String> onChunk) {
        checkText(request.message());
        AiSession session = resolveSession(userId, request.sessionId(), request.message());
        List<LlmMessage> history = loadHistory(session.getId(), 10);
        saveMessage(session.getId(), "user", request.message(), null, null);
        String hotelJson = tryHotelIntent(request.message());
        if (hotelJson != null) {
            onChunk.accept(hotelJson);
            saveMessage(session.getId(), "assistant", hotelJson, null, "hotel-recommend");
            touchSession(session);
            return new ChatResponse(session.getId(), hotelJson, false, "hotel-recommend");
        }
        if (!llmClient.isConfigured()) {
            onChunk.accept(DEGRADED_ANSWER);
            saveMessage(session.getId(), "assistant", DEGRADED_ANSWER, null, "not-configured");
            touchSession(session);
            return new ChatResponse(session.getId(), DEGRADED_ANSWER, true, "not-configured");
        }
        StringBuilder buffer = new StringBuilder();
        List<LlmMessage> messages = buildMessages(history, request.message());
        llmClient.streamChat(messages, chunk -> {
            buffer.append(chunk);
            onChunk.accept(chunk);
        });
        saveMessage(session.getId(), "assistant", buffer.toString(), null, llmClient.model());
        touchSession(session);
        return new ChatResponse(session.getId(), buffer.toString(), false, llmClient.model());
    }

    public List<AiSession> sessions(Long userId) {
        return sessionMapper.selectList(new LambdaQueryWrapper<AiSession>()
                .eq(AiSession::getUserId, userId)
                .orderByDesc(AiSession::getLastMessageTime)
                .orderByDesc(AiSession::getId));
    }

    public List<AiMessage> messages(Long userId, Long sessionId) {
        AiSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BusinessException(404, "会话不存在");
        }
        if (!session.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权查看该会话");
        }
        return messageMapper.selectList(new LambdaQueryWrapper<AiMessage>()
                .eq(AiMessage::getSessionId, sessionId)
                .orderByAsc(AiMessage::getId));
    }

    public void deleteSession(Long userId, Long sessionId) {
        AiSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BusinessException(404, "会话不存在");
        }
        if (!session.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权删除该会话");
        }
        messageMapper.delete(new LambdaQueryWrapper<AiMessage>()
                .eq(AiMessage::getSessionId, sessionId));
        sessionMapper.deleteById(sessionId);
    }

    /** 一键清空当前用户全部会话（含消息），返回删除的会话数 */
    public int deleteAllSessions(Long userId) {
        java.util.List<AiSession> mine = sessionMapper.selectList(new LambdaQueryWrapper<AiSession>()
                .eq(AiSession::getUserId, userId)
                .select(AiSession::getId));
        if (mine.isEmpty()) {
            return 0;
        }
        java.util.List<Long> ids = mine.stream().map(AiSession::getId).collect(java.util.stream.Collectors.toList());
        messageMapper.delete(new LambdaQueryWrapper<AiMessage>()
                .in(AiMessage::getSessionId, ids));
        sessionMapper.deleteBatchIds(ids);
        return ids.size();
    }

    private void checkText(String text) {
        if (!contentAuditService.isSafe(text)) {
            throw new BusinessException(400, "内容包含敏感词，请调整后再发送");
        }
    }

    private AiSession resolveSession(Long userId, Long sessionId, String message) {
        if (sessionId != null) {
            AiSession session = sessionMapper.selectById(sessionId);
            if (session == null) {
                throw new BusinessException(404, "会话不存在");
            }
            if (!session.getUserId().equals(userId)) {
                throw new BusinessException(403, "无权访问该会话");
            }
            return session;
        }
        AiSession session = new AiSession();
        session.setUserId(userId);
        session.setTitle(message.length() > 20 ? message.substring(0, 20) : message);
        session.setModel(llmClient.isConfigured() ? llmClient.model() : "not-configured");
        session.setMessageCount(0);
        session.setLastMessageTime(LocalDateTime.now());
        sessionMapper.insert(session);
        return session;
    }

    private void touchSession(AiSession session) {
        AiSession update = new AiSession();
        update.setId(session.getId());
        update.setLastMessageTime(LocalDateTime.now());
        Long count = messageMapper.selectCount(new LambdaQueryWrapper<AiMessage>()
                .eq(AiMessage::getSessionId, session.getId()));
        update.setMessageCount(count == null ? 0 : count.intValue());
        sessionMapper.updateById(update);
    }

    private void saveMessage(Long sessionId, String role, String content, Integer tokens, String model) {
        AiMessage message = new AiMessage();
        message.setSessionId(sessionId);
        message.setRole(role);
        message.setContent(content);
        message.setTokens(tokens);
        message.setModel(model);
        messageMapper.insert(message);
    }

    private List<LlmMessage> loadHistory(Long sessionId, int limit) {
        List<AiMessage> recent = messageMapper.selectList(new LambdaQueryWrapper<AiMessage>()
                .eq(AiMessage::getSessionId, sessionId)
                .orderByDesc(AiMessage::getId)
                .last("limit " + limit));
        Collections.reverse(recent);
        List<LlmMessage> history = new ArrayList<>();
        for (AiMessage item : recent) {
            if (StringUtils.hasText(item.getContent())) {
                history.add(new LlmMessage(item.getRole(), item.getContent()));
            }
        }
        return history;
    }

    private List<LlmMessage> buildMessages(List<LlmMessage> history, String userMessage) {
        List<LlmMessage> messages = new ArrayList<>();
        messages.add(LlmMessage.system(SystemPrompts.TOUR_GUIDE));
        // 行程规划意图时，把目的地酒店候选注入上下文，让 AI 把住宿安排进行程
        LlmMessage hotelCtx = hotelContext(userMessage);
        if (hotelCtx != null) {
            messages.add(hotelCtx);
        }
        messages.addAll(history);
        messages.add(LlmMessage.user(userMessage));
        return messages;
    }

    /** 检测是否为"规划行程"类请求 */
    private boolean isTripPlanning(String message) {
        return message != null
                && message.matches(".*(规划|安排|设计|制定).*(行程|路线|线路|旅行|旅游|攻略).*|.*(行程|路线|线路).*(规划|安排|设计|制定).*");
    }

    /**
     * 行程规划上下文注入：把目的地真实酒店（性价比 Top5）作为 system 消息提供给 LLM，
     * 让生成的行程包含"住宿：xx酒店"安排。未命中意图或无酒店数据时返回 null。
     */
    private LlmMessage hotelContext(String message) {
        if (!isTripPlanning(message)) {
            return null;
        }
        String city = extractCity(message);
        List<Hotel> hotels;
        try {
            hotels = hotelService.recommend(city.isEmpty() ? null : city, null, null, 5);
        } catch (Exception e) {
            return null;
        }
        if (hotels.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder(
                "【目的地真实酒店候选，按性价比排序】请结合以下酒店把住宿安排进行程："
                        + "每天的最后加一行「住宿：酒店名（参考价 xx元/晚）」，住宿尽量安排在当天游玩的城市。\n");
        for (Hotel h : hotels) {
            sb.append("- ").append(h.getName())
                    .append("（").append(h.getCity() == null ? "-" : h.getCity())
                    .append("，评分").append(h.getRating() == null ? "-" : h.getRating())
                    .append("，参考价").append(h.getPrice() == null ? "-" : h.getPrice()).append("元/晚）\n");
        }
        return LlmMessage.system(sb.toString());
    }

    /** 检测酒店/住宿意图，返回含酒店卡片的 JSON，无意图返回 null */
    private String tryHotelIntent(String message) {
        if (message == null || !message.matches(".*(?:酒店|住宿|住哪|订房|客栈|民宿|性价比.*住|住.*性价比|推荐.*酒店|酒店.*推荐).*")) {
            return null;
        }
        String city = extractCity(message);
        List<Hotel> hotels = hotelService.recommend(city, null, null, 6);
        if (hotels.isEmpty()) {
            return null;
        }
        String intro = city.isEmpty()
                ? "根据性价比排行（评分50%+销量15%+价格优势20%+距离15%），为你精选 " + hotels.size() + " 家酒店："
                : "为你精选 " + city + " 性价比最高的 " + hotels.size() + " 家酒店：";
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("text", intro);
            payload.put("hotels", hotels);
            return objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            return null;
        }
    }

    private String extractCity(String text) {
        String[] cities = {"广州", "上海", "北京", "杭州", "成都", "三亚", "西安", "丽江",
                "厦门", "桂林", "深圳", "重庆", "苏州", "长沙", "武汉", "青岛", "昆明", "大连", "天津", "珠海", "佛山"};
        for (String c : cities) {
            if (text.contains(c)) return c;
        }
        return "";
    }
}