package com.edushare.notification.push;

import com.edushare.notification.dto.NotificationPushEvent;
import com.edushare.notification.dto.RedisPushMessage;
import jakarta.annotation.PostConstruct;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Redis 开启时实际的 NotificationPushSender bean（@Primary 覆盖进程内实现）。
 *
 * push() 只负责把消息广播到 Redis 频道（含本实例）；本机投递由
 * RedisNotificationBroadcaster 的订阅回调完成，这样每个实例只会把消息投递到
 * 本机真正持有该 userId SSE 连接的地方。subscribe()/unsubscribe() 仍委托本地，
 * 因为 SSE 长连接始终建立在接收请求的那台实例上。
 *
 * 仅在 edushare.notification.redis.enabled=true 时装配；enabled=false 时本 bean 不创建，
 * SseNotificationPushService 仍是唯一实现，行为与改动前完全一致。
 */
@Service
@Primary
@ConditionalOnProperty(name = "edushare.notification.redis.enabled", havingValue = "true", matchIfMissing = false)
public class CompositeNotificationPushService implements NotificationPushSender {

    private final SseNotificationPushService local;
    private final RedisNotificationBroadcaster broadcaster;

    public CompositeNotificationPushService(SseNotificationPushService local,
                                            RedisNotificationBroadcaster broadcaster) {
        this.local = local;
        this.broadcaster = broadcaster;
    }

    @PostConstruct
    public void initLocalPushHandler() {
        broadcaster.setLocalPushHandler(msg -> local.push(msg.getUserId(), msg.getEvent()));
    }

    @Override
    public void subscribe(Long userId, SseEmitter emitter) {
        local.subscribe(userId, emitter);
    }

    @Override
    public void subscribe(Long userId, String sessionId, SseEmitter emitter) {
        local.subscribe(userId, sessionId, emitter);
    }

    @Override
    public void push(Long userId, NotificationPushEvent event) {
        broadcaster.publish(userId, event);
    }

    @Override
    public void unsubscribe(Long userId) {
        local.unsubscribe(userId);
    }
}
