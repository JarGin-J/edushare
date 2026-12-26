package com.edushare.notification.dto;

import lombok.Data;

/**
 * Redis Pub/Sub 广播载荷：把「接收者 userId + 推送事件」打包发布，
 * 各实例的订阅者收到后按 userId 投递到本机 SSE 连接。
 */
@Data
public class RedisPushMessage {
    private Long userId;
    private NotificationPushEvent event;
}
