package com.wenlv.config;

import com.wenlv.module.trip.ws.TripRealtimeHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket 配置：注册行程实时通知的原生端点 /ws/trips。
 *
 * 客户端连上后发送 {"tripId":7} 订阅；行程发生变更时服务端推送 {"tripId":7,"type":"..."}，
 * 前端收到后立即刷新（数据仍走 REST/JWT）。
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final TripRealtimeHandler tripRealtimeHandler;

    public WebSocketConfig(TripRealtimeHandler tripRealtimeHandler) {
        this.tripRealtimeHandler = tripRealtimeHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(tripRealtimeHandler, "/ws/trips").setAllowedOriginPatterns("*");
    }
}