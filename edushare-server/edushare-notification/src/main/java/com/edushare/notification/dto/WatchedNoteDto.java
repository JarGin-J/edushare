package com.edushare.notification.dto;

import lombok.Data;

/** 我插眼的笔记（发现页「关注/插眼」Tab 展示用），字段与客户端 Note DTO 对齐 */
@Data
public class WatchedNoteDto {
    private Long id;
    private Long offeringId;
    private Long userId;
    private String title;
    private String content;
    private String visibility;
    private String auditStatus;
    private String knowledgeStatus;
    private Integer currentVersion;
    private java.util.List<String> topics;
    private Boolean liked = false;
    private Long likeCount = 0L;
    private String authorAvatar;
    private String authorNickname;
}
