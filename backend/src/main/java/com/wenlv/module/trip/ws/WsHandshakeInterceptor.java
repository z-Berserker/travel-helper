package com.wenlv.module.trip.ws;

import com.wenlv.security.JwtUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * /ws/trips 握手 JWT 校验。
 *
 * 浏览器原生 WebSocket 无法自定义请求头，token 通过查询参数携带（wss 下由 TLS 保护）。
 * 仅校验签名与有效期：被拉黑/禁用的 token 拦截由 REST 层保证，本通道只推送
 * "行程有变更"的信号（不含业务数据），即使极小窗口内的失效 token 也无信息泄露风险。
 */
@Component
public class WsHandshakeInterceptor implements HandshakeInterceptor {

    private static final Logger log = LoggerFactory.getLogger(WsHandshakeInterceptor.class);

    private final JwtUtil jwtUtil;

    public WsHandshakeInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        if (request instanceof ServletServerHttpRequest servletRequest) {
            String token = servletRequest.getServletRequest().getParameter("token");
            if (token != null && !token.isBlank()) {
                try {
                    jwtUtil.parse(token);
                    return true;
                } catch (Exception e) {
                    log.warn("WebSocket 握手拒绝：token 无效或已过期, uri={}", request.getURI());
                    return false;
                }
            }
        }
        return false;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // 无需处理
    }
}
