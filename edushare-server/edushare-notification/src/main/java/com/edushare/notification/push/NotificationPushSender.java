package com.edushare.notification.push;

import com.edushare.notification.dto.NotificationPushEvent;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 站内消息实时推送抽象。
 * 当前实现为进程内 SSE；将来多实例部署时可替换为 Redis Pub/Sub 广播实现，
 * 上层（NotificationServiceImpl）无需改动。
 */
public interface NotificationPushSender {

    /** 建立某用户的 SSE 长连接 */
    void subscribe(Long userId, SseEmitter emitter);
    /** 按登录会话建立 SSE 长连接：同账号多端连接互不覆盖 */
    void subscribe(Long userId, String sessionId, SseEmitter emitter);

    /** 向某用户推送一条消息；该用户无在线连接时静默返回（消息本体已在 MySQL，断线靠重连补偿） */
    void push(Long userId, NotificationPushEvent event);

    /** 主动断开某用户的连接 */
    void unsubscribe(Long userId);
}
