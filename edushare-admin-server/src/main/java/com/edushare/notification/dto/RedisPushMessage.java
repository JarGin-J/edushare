package com.edushare.notification.dto;

import lombok.Data;

/** Redis Pub/Sub 广播载荷：userId + 推送事件，JSON 结构与 C 端完全一致。 */
@Data
public class RedisPushMessage {
    private Long userId;
    private NotificationPushEvent event;
}
