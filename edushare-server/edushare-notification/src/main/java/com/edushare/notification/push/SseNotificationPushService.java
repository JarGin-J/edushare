package com.edushare.notification.push;

import com.edushare.notification.dto.NotificationPushEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 进程内 SSE 推送实现：按 userId + sessionId 保持每个会话的长连接。
 * 消息本体由 NotificationServiceImpl 先写入 MySQL，这里只负责"立刻通知在线客户端"。
 * 客户端断线时消息仍在库里，重连后通过未读数接口补偿。
 */
@Service
public class SseNotificationPushService implements NotificationPushSender {

    private static final Logger log = LoggerFactory.getLogger(SseNotificationPushService.class);
    /**
     * SSE 超时设为 1 小时（0 在 Spring 中并非"永不超时"，而是使用 MVC 默认超时约 30 秒，
     * 会导致连接被反复掐断并抛 AsyncRequestTimeoutException）。
     * 配合每 25 秒心跳保活与客户端断线重连，长时间连接稳定；即便超时，客户端也会自动重连。
     */
    private static final long SSE_TIMEOUT = 60L * 60 * 1000;

    private final ObjectMapper objectMapper;
    /** key=userId + "|" + sessionId：同一账号多端连接互不覆盖，挤下线只断开旧会话 */
    private final Map<String, SseEmitter> emitters = new ConcurrentHashMap<>();

    private static String key(Long userId, String sessionId) {
        return userId + "|" + (sessionId == null ? "" : sessionId);
    }

    public SseNotificationPushService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void subscribe(Long userId, SseEmitter emitter) {
        subscribe(userId, null, emitter);
    }

    /** 按会话 ID 订阅：同账号多端连接各自保留，避免新登录端把旧端 SSE 顶掉导致收不到挤下线通知 */
    public void subscribe(Long userId, String sessionId, SseEmitter emitter) {
        if (userId == null) {
            return;
        }
        String key = key(userId, sessionId);
        SseEmitter old = emitters.put(key, emitter);
        if (old != null) {
            try {
                old.complete();
            } catch (Exception ignored) {
                // 关闭旧连接失败不影响新连接
            }
        }
        emitter.onCompletion(() -> emitters.remove(key, emitter));
        emitter.onTimeout(() -> emitters.remove(key, emitter));
        emitter.onError(e -> emitters.remove(key, emitter));
        try {
            emitter.send(SseEmitter.event().name("connected").data("ok"));
        } catch (IOException e) {
            emitters.remove(key, emitter);
        }
    }

    @Override
    public void push(Long userId, NotificationPushEvent event) {
        if (userId == null || event == null) {
            return;
        }
        String prefix = userId + "|";
        String targetSession = event.getTargetSessionId();
        String data;
        try {
            data = objectMapper.writeValueAsString(event);
        } catch (Exception e) {
            return;
        }
        for (Map.Entry<String, SseEmitter> entry : emitters.entrySet()) {
            if (!entry.getKey().startsWith(prefix)) continue;
            // KICK_OUT 指定了旧 sid 时只通知旧会话；普通站内消息仍广播该用户全部在线会话
            if (targetSession != null && !targetSession.isBlank()
                    && !entry.getKey().equals(key(userId, targetSession))) continue;
            SseEmitter emitter = entry.getValue();
            try {
                emitter.send(SseEmitter.event().name("notification").data(data));
            } catch (IOException | IllegalStateException e) {
                emitters.remove(entry.getKey(), emitter);
                log.debug("SSE 推送失败，移除断线连接, key={}", entry.getKey());
            }
        }
    }

    @Override
    public void unsubscribe(Long userId) {
        if (userId == null) {
            return;
        }
        String prefix = userId + "|";
        for (String key : emitters.keySet()) {
            if (!key.startsWith(prefix)) continue;
            SseEmitter emitter = emitters.remove(key);
            if (emitter != null) {
                try {
                    emitter.complete();
                } catch (Exception ignored) {
                    // 忽略关闭异常
                }
            }
        }
    }

    /** 心跳：每 25 秒发一次注释行，保持连接不被中间代理断开 */
    @Scheduled(fixedDelay = 25000)
    public void heartbeat() {
        if (emitters.isEmpty()) {
            return;
        }
        for (Map.Entry<String, SseEmitter> entry : emitters.entrySet()) {
            try {
                entry.getValue().send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException e) {
                emitters.remove(entry.getKey(), entry.getValue());
            }
        }
    }

    /** 供 Controller 创建 emitter 时读取超时配置 */
    public static long timeout() {
        return SSE_TIMEOUT;
    }
}
