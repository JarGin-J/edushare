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

/** JWT 签发与解析工具。密钥来自服务端配置（JWT_SECRET），不写入客户端。 */
@Component
public class JwtTokenProvider {

    private final SecretKey key;
    private final long expireMillis;
    private final long refreshExpireMillis;
    /** Web 端长 token 空闲时长（默认 2 小时），App 端沿用 refresh-days（默认 7 天） */
    private final long webRefreshExpireMillis;
    /** Web 端 access token 短周期（默认 60 分钟），到期靠长 token 静默续期并换发新的长 token */
    private final long webAccessMillis;

    public JwtTokenProvider(
            @Value("${edushare.jwt.secret:CHANGE_ME_JWT_SECRET_32_BYTES_MINIMUM_KEY}") String secret,
            @Value("${edushare.jwt.expire-hours:24}") long expireHours,
            @Value("${edushare.jwt.refresh-days:7}") long refreshDays,
            @Value("${edushare.jwt.web-refresh-hours:2}") long webRefreshHours,
            @Value("${edushare.jwt.web-access-minutes:60}") long webAccessMinutes) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireMillis = expireHours * 3600_000L;
        this.refreshExpireMillis = refreshDays * 24 * 3600_000L;
        this.webRefreshExpireMillis = (webRefreshHours <= 0 ? 2 : webRefreshHours) * 3600_000L;
        long accessMinutes = webAccessMinutes <= 0 ? 60 : webAccessMinutes;
        // Web access 有效期不超过时长的 1 小时上限，避免长于空闲窗口导致无法及时续期
        long webAccess = accessMinutes * 60_000L;
        this.webAccessMillis = webAccess >= this.webRefreshExpireMillis ? this.webRefreshExpireMillis / 2 : webAccess;
    }

    public String createToken(Long userId) { return create(userId, "access", expireMillis, null, null); }
    public String createToken(Long userId, String sessionId) { return create(userId, "access", expireMillis, sessionId, null); }
    public String createToken(Long userId, String sessionId, String platform) {
        return create(userId, "access", accessTtl(platform), sessionId, platform);
    }

    /** 按平台区分 access 有效期：Web 使用短周期（保证活跃期间不断通过长 token 续期），App 沿用 expire-hours。 */
    private long accessTtl(String platform) {
        return "WEB".equalsIgnoreCase(platform) ? webAccessMillis : expireMillis;
    }
    public String createRefreshToken(Long userId) { return create(userId, "refresh", refreshExpireMillis, null, null); }
    public String createRefreshToken(Long userId, String sessionId) { return create(userId, "refresh", refreshExpireMillis, sessionId, null); }
    public String createRefreshToken(Long userId, String sessionId, String platform) {
        return create(userId, "refresh", refreshTtl(platform), sessionId, platform);
    }

    /** 按平台区分长 token 有效期：WEB 2 小时（无操作即失效），APP 7 天。 */
    private long refreshTtl(String platform) {
        return "WEB".equalsIgnoreCase(platform) ? webRefreshExpireMillis : refreshExpireMillis;
    }

    private String create(Long userId, String type, long ttlMillis, String sessionId, String platform) {
        Date now = new Date();
        var builder = Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("type", type)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + ttlMillis));
        if (sessionId != null && !sessionId.isBlank()) builder.claim("sid", sessionId);
        if (platform != null && !platform.isBlank()) builder.claim("pf", platform);
        return builder.signWith(key, SignatureAlgorithm.HS256).compact();
    }

    /** 读取 JWT 中的登录端（APP / WEB），旧 token 无该声明返回 null。 */
    public String getPlatform(String token) {
        try { return parse(token).get("pf", String.class); } catch (Exception e) { return null; }
    }

    public Long getUserId(String token) { return Long.valueOf(parse(token).getSubject()); }
    /** 读取 JWT 中的会话 ID（旧 token 无 sid 返回 null，保持兼容）。 */
    public String getSessionId(String token) {
        try { return parse(token).get("sid", String.class); } catch (Exception e) { return null; }
    }
    public boolean validateRefresh(String token) {
        try { return "refresh".equals(parse(token).get("type", String.class)); }
        catch (Exception e) { return false; }
    }
    private Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }
    public boolean validate(String token) {
        try {
            Claims claims = parse(token);
            String type = claims.get("type", String.class);
            if ("refresh".equals(type)) return false;
            Long.valueOf(claims.getSubject());
            return true;
        } catch (Exception e) { return false; }
    }
}
