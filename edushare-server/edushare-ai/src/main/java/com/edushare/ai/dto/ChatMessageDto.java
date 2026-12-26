package com.edushare.ai.dto;

import lombok.Data;

/** 对话消息 DTO */
@Data
public class ChatMessageDto {
    private Long id;
    /** USER / ASSISTANT */
    private String role;
    private String content;
    private String createdAt;
}
