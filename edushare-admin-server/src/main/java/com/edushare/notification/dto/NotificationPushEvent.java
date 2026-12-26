package com.edushare.notification.dto;

import lombok.Data;

/** 站内消息实时推送载荷（SSE data 字段），与 C 端 RedisPushMessage 内的 event 结构保持一致。 */
@Data
public class NotificationPushEvent {
    private Long notificationId;
    private Long noteId;
    private String noteTitle;
    private Long actorId;
    private String actorName;
    private String commentContent;
    /** COMMENT / PUBLISH / SYSTEM */
    private String type;
    private String createdAt;
}
