package com.wenlv.config;

import com.wenlv.module.trip.ws.TripRealtimeHandler;
import com.wenlv.module.trip.ws.WsHandshakeInterceptor;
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
    private final WsHandshakeInterceptor wsHandshakeInterceptor;

    public WebSocketConfig(TripRealtimeHandler tripRealtimeHandler,
                           WsHandshakeInterceptor wsHandshakeInterceptor) {
        this.tripRealtimeHandler = tripRealtimeHandler;
        this.wsHandshakeInterceptor = wsHandshakeInterceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // 收紧允许的来源：仅本地开发地址（生产同源部署走 nginx 不受影响）；
        // 握手时校验查询参数中的 JWT（WsHandshakeInterceptor），未登录连接直接拒绝
        registry.addHandler(tripRealtimeHandler, "/ws/trips")
                .addInterceptors(wsHandshakeInterceptor)
                .setAllowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*");
    }
}