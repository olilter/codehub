package com.codehub.security;

import com.codehub.config.CodeHubProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtUtil {
    private final SecretKey key;
    private final long expireMillis;

    public JwtUtil(CodeHubProperties props) {
        String secret = props.getJwt().getSecret();
        if (secret == null || secret.isBlank() || secret.contains("change-me") || secret.startsWith("your-")) {
            throw new IllegalStateException("JWT 密钥未正确配置：请设置环境变量 CODEHUB_JWT_SECRET 或在 backend/config/secrets-local.yml 填入随机密钥（模板占位值不可用）");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireMillis = props.getJwt().getExpireHours() * 3600_000L;
    }

    public String generate(Long userId, String username) {
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expireMillis))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }
}