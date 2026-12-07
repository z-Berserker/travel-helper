package com.wenlv.security;

import com.wenlv.module.user.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 生成与解析。
 */
@Component
public class JwtUtil {

    private static final Logger log = LoggerFactory.getLogger(JwtUtil.class);

    private final SecretKey key;
    private final long expireHours;

    public JwtUtil(@Value("${jwt.secret}") String secret,
                   @Value("${jwt.expire-hours:12}") long expireHours) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireHours = expireHours;
        // 防止开发默认密钥被带上生产：使用默认值时在启动日志中醒目告警
        if (secret.startsWith("mxyxy-demo-dev-secret")) {
            log.warn("!! JWT 正在使用开发默认密钥，仅限本地开发。生产部署必须通过环境变量 JWT_SECRET 覆盖，否则任何人可用该密钥伪造登录态 !!");
        }
    }

    public String generate(User user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expireHours * 3600 * 1000);
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("uid", user.getId())
                .claim("username", user.getUsername())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long getExpireHours() {
        return expireHours;
    }
}