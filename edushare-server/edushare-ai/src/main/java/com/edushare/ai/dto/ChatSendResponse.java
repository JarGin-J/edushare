package com.edushare.ai.dto;

import lombok.Data;

/** 发送问答后的响应：用户消息 + AI 回答 */
@Data
public class ChatSendResponse {
    private Long sessionId;
    private String userContent;
    private String answer;
}
