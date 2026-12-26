package com.edushare.ai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** AI 对话记录表 ai_chat_message */
@Data
@TableName("ai_chat_message")
public class AiChatMessage {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("session_id") private Long sessionId;
    /** 角色：USER / ASSISTANT */
    private String role;
    private String content;
    @TableField("created_at") private LocalDateTime createdAt;
}
