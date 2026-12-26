package com.edushare.learningpass.chaoxing.session;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 学习通会话仓库：按智学汇用户 ID 隔离，内存保存，不落库、不写日志。
 *
 * <p>每个用户最多一个会话；会话 TTL 到期后需重新导入 Cookie。</p>
 */
@Component
public class ChaoxingSessionStore {

    private final Map<Long, ChaoxingSession> sessions = new ConcurrentHashMap<>();

    /** 会话有效期（分钟） */
    @Value("${edushare.chaoxing.session-ttl-minutes:30}")
    private int ttlMinutes;

    public void save(Long userId, ChaoxingSession session) {
        evictExpired();
        sessions.put(userId, session);
    }

    /**
     * 取会话；不存在或已过期时返回 null。
     * 过期会话会立即移除，调用方应提示用户重新导入 Cookie。
     */
    public ChaoxingSession get(Long userId) {
        ChaoxingSession session = sessions.get(userId);
        if (session == null) {
            return null;
        }
        if (session.isExpired(ttlMinutesToMillis())) {
            sessions.remove(userId, session);
            return null;
        }
        return session;
    }

    public void remove(Long userId) {
        sessions.remove(userId);
    }

    private void evictExpired() {
        long ttl = ttlMinutesToMillis();
        for (Map.Entry<Long, ChaoxingSession> entry : sessions.entrySet()) {
            if (entry.getValue().isExpired(ttl)) {
                sessions.remove(entry.getKey(), entry.getValue());
            }
        }
    }

    private long ttlMinutesToMillis() {
        return (long) Math.max(1, ttlMinutes) * 60 * 1000;
    }
}
