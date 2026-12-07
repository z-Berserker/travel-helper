package com.wenlv.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wenlv.common.Result;
import com.wenlv.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.util.List;

/**
 * 安全配置：无状态 JWT 鉴权、CORS、统一 401/403 响应。
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectMapper objectMapper;
    /** 接口文档（Swagger/Knife4j）是否允许匿名访问；默认 false，公网暴露时不会泄露全部接口清单 */
    private final boolean apiDocsPublic;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          ObjectMapper objectMapper,
                          @Value("${app.api-docs.public:false}") boolean apiDocsPublic) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.objectMapper = objectMapper;
        this.apiDocsPublic = apiDocsPublic;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    // 仅登录/注册/健康检查/静态资源对匿名开放
                    auth.requestMatchers(
                                    "/api/v1/auth/login",
                                    "/api/v1/auth/register",
                                    "/api/v1/health",
                                    "/favicon.ico",
                                    "/uploads/**",
                                    "/ws/**",
                                    "/error")
                            .permitAll();
                    // 接口文档：默认仅管理员可见，避免公网暴露后被扫描器获取全部接口清单
                    String[] docPaths = {
                            "/doc.html",
                            "/webjars/**",
                            "/v3/api-docs/**",
                            "/swagger-ui/**",
                            "/swagger-ui.html",
                            "/swagger-resources/**"
                    };
                    if (apiDocsPublic) {
                        auth.requestMatchers(docPaths).permitAll();
                    } else {
                        auth.requestMatchers(docPaths).hasRole("ADMIN");
                    }
                    auth.requestMatchers("/api/v1/users/**").hasRole("ADMIN");
                    auth.requestMatchers("/api/v1/dataset/**").hasRole("ADMIN");
                    // 景区互动（评论/打卡）对登录用户开放，须放在 attractions 写操作 ADMIN 规则之前
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/attractions/*/reviews").authenticated();
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/attractions/*/checkin").authenticated();
                    auth.requestMatchers(HttpMethod.DELETE, "/api/v1/attractions/*/checkin").authenticated();
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/attractions/**").hasRole("ADMIN");
                    auth.requestMatchers(HttpMethod.PUT, "/api/v1/attractions/**").hasRole("ADMIN");
                    auth.requestMatchers(HttpMethod.DELETE, "/api/v1/attractions/**").hasRole("ADMIN");
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/hotels/**").hasRole("ADMIN");
                    auth.requestMatchers(HttpMethod.PUT, "/api/v1/hotels/**").hasRole("ADMIN");
                    auth.requestMatchers(HttpMethod.DELETE, "/api/v1/hotels/**").hasRole("ADMIN");
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/files/upload").hasRole("ADMIN");
                    auth.requestMatchers(HttpMethod.DELETE, "/api/v1/files").hasRole("ADMIN");
                    auth.anyRequest().authenticated();
                })
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(this::unauthorized)
                        .accessDeniedHandler((request, response, ex) -> writeJson(response, 403, "无权限访问")))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        // 允许本机及常见内网网段的来源，避免局域网（如 http://10.x.x.x:5173）访问时被 CORS 拦截
        configuration.setAllowedOriginPatterns(List.of(
                "http://localhost:*",
                "http://127.0.0.1:*",
                "http://10.*:*",
                "http://172.*:*",
                "http://192.168.*:*"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    private void unauthorized(HttpServletRequest request,
                              HttpServletResponse response,
                              org.springframework.security.core.AuthenticationException ex) throws IOException {
        writeJson(response, 401, "未登录或登录已失效");
    }

    private void writeJson(HttpServletResponse response, int code, String message) throws IOException {
        response.setStatus(code);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(code, message)));
    }
}