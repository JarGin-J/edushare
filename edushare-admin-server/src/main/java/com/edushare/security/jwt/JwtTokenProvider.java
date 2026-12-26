package com.edushare.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 签发与解析工具。密钥来自服务端配置（JWT_SECRET），不写入客户端。
 */
@Component
public class JwtTokenProvider {

    private final SecretKey key;
    private final long expireMillis;
    private final long refreshExpireMillis;

    public JwtTokenProvider(
            @Value("${edushare.jwt.secret:CHANGE_ME_JWT_SECRET_32_BYTES_MINIMUM_KEY}") String secret,
            @Value("${edushare.jwt.expire-hours:24}") long expireHours,
            @Value("${edushare.jwt.refresh-days:7}") long refreshDays) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireMillis = expireHours * 3600_000L;
        this.refreshExpireMillis = refreshDays * 24 * 3600_000L;
    }

    /** 签发 access Token（短期），携带 type=access。仅携带用户 ID，不含密码。 */
    public String createToken(Long userId) {
        return create(userId, "access", expireMillis);
    }

    /** 签发 refresh Token（长期），携带 type=refresh，仅用于换发 access Token。 */
    public String createRefreshToken(Long userId) {
        return create(userId, "refresh", refreshExpireMillis);
    }

    private String create(Long userId, String type, long ttlMillis) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("type", type)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + ttlMillis))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    /** 解析并校验 Token，返回用户 ID；无效时抛出异常。 */
    public Long getUserId(String token) {
        Claims claims = parse(token);
        return Long.valueOf(claims.getSubject());
    }

    /** 校验是否为有效的 refresh Token（type=refresh）。 */
    public boolean validateRefresh(String token) {
        try {
            Claims claims = parse(token);
            return "refresh".equals(claims.get("type", String.class));
        } catch (Exception e) {
            return false;
        }
    }

    private Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean validate(String token) {
        try {
            Claims claims = parse(token);
            // 拒绝 refresh token 充当 access token；历史 token 无 type claim 视为 access，保持兼容
            String type = claims.get("type", String.class);
            if ("refresh".equals(type)) {
                return false;
            }
            Long.valueOf(claims.getSubject()); // 保持原有 subject 合法性校验
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
