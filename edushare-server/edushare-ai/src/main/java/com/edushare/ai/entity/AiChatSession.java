package com.edushare.ai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** AI 学习对话会话表 ai_chat_session */
@Data
@TableName("ai_chat_session")
public class AiChatSession {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("user_id") private Long userId;
    /** 上下文：NOTE 笔记 / KNOWLEDGE 知识点 / COURSE 课程 / PERSONAL 个人学习 */
    @TableField("context_type") private String contextType;
    @TableField("context_id") private Long contextId;
    private String title;
    @TableField("created_at") private LocalDateTime createdAt;
    @TableField("updated_at") private LocalDateTime updatedAt;
}
