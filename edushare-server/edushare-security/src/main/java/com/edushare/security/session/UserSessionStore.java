package com.edushare.security.session;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 单端在线会话存储（Redis）：同一账号同一时间只保留一个有效会话，新登录会使旧会话失效。
 * - 会话空闲时长：App 7 天、Web 2 小时，每次真实操作自动续期（滑动过期）；
 * - 会话同时记录登录端与设备标识，用于判断新登录是否来自「另一台设备」：
 *   同一设备重新登录只替换会话，不触发「另一设备登录」下线提醒；
 *   不同设备（或 App / Web 不同端）登录才提醒并将旧设备踢下线。
 */
@Component
public class UserSessionStore {

    private static final String PREFIX = "edushare:session:";
    private static final String SEPARATOR = "|";
    public static final String PLATFORM_APP = "APP";
    public static final String PLATFORM_WEB = "WEB";

    private final StringRedisTemplate redis;
    private final Duration appIdle;
    private final Duration webIdle;
    /** Redis 不可用时的本地兜底（单会话），语义与 Redis 一致 */
    private final Map<Long, LocalSession> localSessions = new ConcurrentHashMap<>();

    public UserSessionStore(StringRedisTemplate redis,
                            @Value("${edushare.jwt.refresh-days:7}") long appIdleDays,
                            @Value("${edushare.jwt.web-refresh-hours:2}") long webIdleHours) {
        this.redis = redis;
        this.appIdle = Duration.ofDays(appIdleDays <= 0 ? 7 : appIdleDays);
        this.webIdle = Duration.ofHours(webIdleHours <= 0 ? 2 : webIdleHours);
    }

    /** 当前会话信息：sessionId + 登录端 + 设备标识 */
    public static class SessionInfo {
        private final String sessionId;
        private final String platform;
        private final String deviceId;

        public SessionInfo(String sessionId, String platform, String deviceId) {
            this.sessionId = sessionId;
            this.platform = normalizePlatform(platform);
            this.deviceId = deviceId;
        }

        public String getSessionId() { return sessionId; }
        public String getPlatform() { return platform; }
        public String getDeviceId() { return deviceId; }
    }

    private static final class LocalSession {
        private final SessionInfo info;
        private volatile long expireAt;

        private LocalSession(SessionInfo info, long expireAt) {
            this.info = info;
            this.expireAt = expireAt;
        }
    }

    /** 统一平台口径：WEB 使用 Web 空闲时长，其余按 App 处理。 */
    public static String normalizePlatform(String platform) {
        return PLATFORM_WEB.equalsIgnoreCase(platform) ? PLATFORM_WEB : PLATFORM_APP;
    }

    public Duration idleDuration(String platform) {
        return PLATFORM_WEB.equalsIgnoreCase(normalizePlatform(platform)) ? webIdle : appIdle;
    }

    private String key(Long userId) {
        return PREFIX + userId;
    }

    private String encode(SessionInfo info) {
        String device = info.getDeviceId() == null ? "" : info.getDeviceId().replace(SEPARATOR, "");
        return info.getSessionId() + SEPARATOR + info.getPlatform() + SEPARATOR + device;
    }

    private SessionInfo decode(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String[] parts = raw.split("\\|", -1);
        if (parts.length == 0 || parts[0].isBlank()) return null;
        String platform = parts.length > 1 && !parts[1].isBlank() ? parts[1] : PLATFORM_APP;
        String deviceId = parts.length > 2 ? parts[2] : null;
        return new SessionInfo(parts[0], platform, deviceId);
    }

    /** 读取当前会话（不校验不续期），用于判断本次登录是否来自另一台设备。 */
    public SessionInfo peek(Long userId) {
        if (userId == null) return null;
        try {
            return decode(redis.opsForValue().get(key(userId)));
        } catch (Exception e) {
            LocalSession local = localSessions.get(userId);
            if (local == null || local.expireAt <= System.currentTimeMillis()) return null;
            return local.info;
        }
    }

    /** 新登录：替换当前会话（单端在线），返回新 sessionId；旧会话随之失效。 */
    public String create(Long userId, String platform, String deviceId) {
        if (userId == null) return null;
        String sid = UUID.randomUUID().toString();
        SessionInfo info = new SessionInfo(sid, normalizePlatform(platform), deviceId);
        Duration idle = idleDuration(info.getPlatform());
        try {
            redis.opsForValue().set(key(userId), encode(info), idle);
        } catch (Exception ignore) {
            // Redis 不可用时由本地兜底记录
        }
        localSessions.put(userId, new LocalSession(info, System.currentTimeMillis() + idle.toMillis()));
        return sid;
    }

    /** 校验会话是否有效并自动续期（真实操作）。会话失效返回 false。 */
    public boolean touch(Long userId, String sessionId, String platform) {
        return touch(userId, sessionId, platform, true);
    }

    /**
     * 校验并选择是否续期。
     * renew=false 用于 SSE 长连接、轮询等后台被动请求：只校验会话仍有效，不计为「有操作」，不延长空闲时间。
     */
    public boolean touch(Long userId, String sessionId, String platform, boolean renew) {
        if (userId == null || sessionId == null || sessionId.isBlank()) return true;
        try {
            SessionInfo current = decode(redis.opsForValue().get(key(userId)));
            if (current == null || !sessionId.equals(current.getSessionId())) return false;
            if (renew) {
                Duration idle = idleDuration(current.getPlatform());
                redis.expire(key(userId), idle);
                localSessions.put(userId, new LocalSession(current, System.currentTimeMillis() + idle.toMillis()));
            }
            return true;
        } catch (Exception e) {
            LocalSession local = localSessions.get(userId);
            if (local == null || !sessionId.equals(local.info.getSessionId())) return false;
            long now = System.currentTimeMillis();
            if (local.expireAt <= now) return false;
            if (renew) local.expireAt = now + idleDuration(local.info.getPlatform()).toMillis();
            return true;
        }
    }

    /** 退出登录：仅当仍为当前会话时作废，避免旧会话退出手误删新登录的会话。 */
    public void invalidate(Long userId, String sessionId) {
        if (userId == null || sessionId == null || sessionId.isBlank()) return;
        try {
            SessionInfo current = decode(redis.opsForValue().get(key(userId)));
            if (current != null && sessionId.equals(current.getSessionId())) {
                redis.delete(key(userId));
            }
        } catch (Exception ignored) {
        }
        LocalSession local = localSessions.get(userId);
        if (local != null && sessionId.equals(local.info.getSessionId())) localSessions.remove(userId);
    }

    /** 强制作废该用户当前会话（旧版无 sid 客户端退出等兜底场景）。 */
    public void invalidateAll(Long userId) {
        if (userId == null) return;
        try {
            redis.delete(key(userId));
        } catch (Exception ignored) {
        }
        localSessions.remove(userId);
    }
}
