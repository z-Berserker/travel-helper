package com.wenlv.security;

import com.wenlv.cache.CacheService;
import com.wenlv.module.user.entity.User;
import com.wenlv.module.user.mapper.UserMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 从 Authorization 头解析 JWT，并校验黑名单、账号状态与角色。
 * ADMIN 角色获得 ROLE_ADMIN，其余登录用户获得 ROLE_USER。
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;
    private final CacheService cacheService;
    private final JdbcTemplate jdbcTemplate;

    public JwtAuthenticationFilter(JwtUtil jwtUtil,
                                   UserMapper userMapper,
                                   CacheService cacheService,
                                   JdbcTemplate jdbcTemplate) {
        this.jwtUtil = jwtUtil;
        this.userMapper = userMapper;
        this.cacheService = cacheService;
        this.jdbcTemplate = jdbcTemplate;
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
                            List<String> roles = jdbcTemplate.queryForList(
                                    "SELECT r.role_code FROM sys_role r "
                                            + "JOIN sys_user_role ur ON ur.role_id = r.id "
                                            + "WHERE ur.user_id = ? AND ur.deleted = 0 AND r.deleted = 0",
                                    String.class, user.getId());
                            user.setRoles(roles);

                            List<SimpleGrantedAuthority> authorities = new ArrayList<>();
                            if (roles.contains("ADMIN")) {
                                authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
                            }
                            authorities.add(new SimpleGrantedAuthority("ROLE_USER"));

                            UsernamePasswordAuthenticationToken authentication =
                                    new UsernamePasswordAuthenticationToken(user, null, authorities);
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