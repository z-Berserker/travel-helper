package com.wenlv.security;

import com.wenlv.cache.CacheService;
import com.wenlv.module.user.entity.User;
import com.wenlv.module.user.mapper.UserMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 从 Authorization 头解析 JWT，并校验黑名单与账号状态。
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;
    private final CacheService cacheService;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, UserMapper userMapper, CacheService cacheService) {
        this.jwtUtil = jwtUtil;
        this.userMapper = userMapper;
        this.cacheService = cacheService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            try {
                if (!cacheService.exists("jwt:blacklist:" + token)) {
                    Claims claims = jwtUtil.parse(token);
                    Number uid = claims.get("uid", Number.class);
                    if (uid != null) {
                        User user = userMapper.selectById(uid.longValue());
                        if (user != null && user.getStatus() != null && user.getStatus() == 1) {
                            UsernamePasswordAuthenticationToken authentication =
                                    new UsernamePasswordAuthenticationToken(
                                            user, null,
                                            List.of(new SimpleGrantedAuthority("ROLE_USER")));
                            authentication.setDetails(
                                    new WebAuthenticationDetailsSource().buildDetails(request));
                            SecurityContextHolder.getContext().setAuthentication(authentication);
                        }
                    }
                }
            } catch (Exception e) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}