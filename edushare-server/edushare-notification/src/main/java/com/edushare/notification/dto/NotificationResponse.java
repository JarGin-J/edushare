package com.edushare.notification.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 站内消息响应（展示用的昵称/笔记标题在查询时填充） */
@Data
public class NotificationResponse {
    private Long id;
    private Long noteId;
    private String noteTitle;
    private Long actorId;
    private String actorName;
    private String commentContent;
    /** 通知类型：COMMENT（插眼笔记有新评论）/ PUBLISH（关注用户发布新笔记） */
    private String type;
    private Boolean read;
    private LocalDateTime createdAt;
}
