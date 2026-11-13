package com.wenlv.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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

    public AiChatService(AiSessionMapper sessionMapper,
                         AiMessageMapper messageMapper,
                         LlmClient llmClient,
                         ContentAuditService contentAuditService) {
        this.sessionMapper = sessionMapper;
        this.messageMapper = messageMapper;
        this.llmClient = llmClient;
        this.contentAuditService = contentAuditService;
    }

    public ChatResponse chat(Long userId, ChatRequest request) {
        checkText(request.message());
        AiSession session = resolveSession(userId, request.sessionId(), request.message());
        List<LlmMessage> history = loadHistory(session.getId(), 10);
        saveMessage(session.getId(), "user", request.message(), null, null);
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
        messages.addAll(history);
        messages.add(LlmMessage.user(userMessage));
        return messages;
    }
}