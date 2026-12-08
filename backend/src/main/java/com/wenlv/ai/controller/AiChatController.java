package com.wenlv.ai.controller;

import com.wenlv.ai.client.LlmClient;
import com.wenlv.ai.dto.ChatRequest;
import com.wenlv.ai.dto.ChatResponse;
import com.wenlv.ai.entity.AiMessage;
import com.wenlv.ai.entity.AiSession;
import com.wenlv.ai.service.AiChatService;
import com.wenlv.common.Result;
import com.wenlv.module.user.entity.User;
import jakarta.annotation.PreDestroy;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 【LLM接入-接口层】普通对话、SSE 流式对话、会话查询。
 */
@RestController
@RequestMapping("/api/v1/ai")
public class AiChatController {

    private final AiChatService aiChatService;
    private final LlmClient llmClient;
    /** 固定大小线程池：避免高并发下线程无限增长拖垮服务 */
    private final ExecutorService executor = Executors.newFixedThreadPool(8, r -> {
        Thread t = new Thread(r, "ai-sse-" + SSE_THREAD_SEQ.incrementAndGet());
        t.setDaemon(true);
        return t;
    });
    private static final AtomicInteger SSE_THREAD_SEQ = new AtomicInteger(0);
    /** 每个用户同一时刻只允许一个流式请求，防止费用失控 */
    private final Map<Long, Boolean> streamingUsers = new ConcurrentHashMap<>();

    public AiChatController(AiChatService aiChatService, LlmClient llmClient) {
        this.aiChatService = aiChatService;
        this.llmClient = llmClient;
    }

    @GetMapping("/config")
    public Result<java.util.Map<String, Object>> config() {
        java.util.Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("configured", llmClient.isConfigured());
        data.put("model", llmClient.model());
        data.put("provider", "openai-compatible");
        return Result.ok(data);
    }

    @PostMapping("/chat")
    public Result<ChatResponse> chat(@AuthenticationPrincipal User user,
                                     @Valid @RequestBody ChatRequest request) {
        return Result.ok(aiChatService.chat(user.getId(), request));
    }

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal User user,
                             @Valid @RequestBody ChatRequest request) {
        if (streamingUsers.putIfAbsent(user.getId(), Boolean.TRUE) != null) {
            throw new com.wenlv.common.BusinessException(429, "你已有一个 AI 回复正在进行，请稍候");
        }
        SseEmitter emitter = new SseEmitter(180_000L);
        Runnable cleanup = () -> streamingUsers.remove(user.getId());
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());
        executor.execute(() -> {
            try {
                aiChatService.stream(user.getId(), request, chunk -> {
                    try {
                        emitter.send(SseEmitter.event().data(chunk));
                    } catch (IOException e) {
                        throw new IllegalStateException("SSE 发送失败", e);
                    }
                });
                emitter.complete();
            } catch (Exception e) {
                try {
                    emitter.send(SseEmitter.event().name("error")
                            .data(e.getMessage() == null ? "AI 服务异常" : e.getMessage()));
                } catch (IOException ignored) {
                    // 客户端可能已断开
                }
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

    @GetMapping("/sessions")
    public Result<List<AiSession>> sessions(@AuthenticationPrincipal User user) {
        return Result.ok(aiChatService.sessions(user.getId()));
    }

    @GetMapping("/sessions/{id}/messages")
    public Result<List<AiMessage>> messages(@AuthenticationPrincipal User user,
                                            @PathVariable Long id) {
        return Result.ok(aiChatService.messages(user.getId(), id));
    }

    @DeleteMapping("/sessions/{id}")
    public Result<Void> deleteSession(@AuthenticationPrincipal User user,
                                      @PathVariable Long id) {
        aiChatService.deleteSession(user.getId(), id);
        return Result.ok();
    }

    /** 一键清空当前登录用户的全部历史会话 */
    @DeleteMapping("/sessions")
    public Result<Integer> clearSessions(@AuthenticationPrincipal User user) {
        return Result.ok(aiChatService.deleteAllSessions(user.getId()));
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }
}