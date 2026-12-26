package com.edushare.ai.dto;

import lombok.Data;

/** 对话会话 DTO */
@Data
public class ChatSessionDto {
    private Long id;
    /** NOTE / KNOWLEDGE / COURSE / PERSONAL */
    private String contextType;
    private Long contextId;
    private String title;
    private String updatedAt;
}
