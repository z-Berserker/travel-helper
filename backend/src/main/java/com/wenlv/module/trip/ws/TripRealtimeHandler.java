package com.wenlv.module.trip.ws;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * 行程实时通知（原生 WebSocket）。
 *
 * 客户端连接 /ws/trips 后发送 {"tripId":7} 订阅某行程；
 * 行程被修改（加/删安排、投票、聊天等）时，服务端向该行程的订阅者推送 {"tripId":7,"type":"change"}，
 * 前端收到后立即拉取最新数据。数据本身仍走 REST（带 JWT），此通道只做“有变化”的信号，避免泄露业务数据。
 */
@Component
public class TripRealtimeHandler extends TextWebSocketHandler {

    private final ConcurrentHashMap<Long, Set<WebSocketSession>> subscribers = new ConcurrentHashMap<>();

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Long tripId = parseTripId(message.getPayload());
        if (tripId != null) {
            subscribers.computeIfAbsent(tripId, k -> new CopyOnWriteArraySet<>()).add(session);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        subscribers.values().forEach(set -> set.remove(session));
        subscribers.entrySet().removeIf(e -> e.getValue().isEmpty());
    }

    private Long parseTripId(String payload) {
        if (payload == null) {
            return null;
        }
        String digits = payload.replaceAll("[^0-9]", "");
        if (digits.isEmpty() || digits.length() > 18) {
            return null;
        }
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 广播“该行程有变化”信号 */
    public void publish(Long tripId, String type) {
        if (tripId == null) {
            return;
        }
        Set<WebSocketSession> set = subscribers.get(tripId);
        if (set == null || set.isEmpty()) {
            return;
        }
        String msg = "{\"tripId\":" + tripId + ",\"type\":\"" + type + "\"}";
        TextMessage text = new TextMessage(msg);
        for (WebSocketSession s : set) {
            try {
                if (s.isOpen()) {
                    synchronized (s) {
                        s.sendMessage(text);
                    }
                }
            } catch (Exception ignored) {
                // 单个连接失败不影响其它订阅者
            }
        }
    }
}