package com.edushare.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通用 AI 生成内容缓存表 ai_generated_content。
 * 相同内容指纹（场景+上下文+问题）命中即复用，避免同一内容多次请求 AI 消耗 token。
 */
@Data
@TableName("ai_generated_content")
public class AiGeneratedContent {

    @TableId(type = IdType.AUTO)
    private Long id;
    /** 内容指纹：场景 + 上下文 + 问题的 SHA-256，唯一 */
    @TableField("content_key")
    private String contentKey;
    /** 场景：NOTE_ANALYZE / AI_CHAT / REPORT_DIAGNOSIS */
    private String scene;
    /** AI 生成内容（结构化 JSON / 回答 / 诊断） */
    @TableField("content_json")
    private String contentJson;
    @TableField("model_name")
    private String modelName;
    @TableField("model_version")
    private String modelVersion;
    /** 命中复用次数（统计省下的 token） */
    @TableField("hit_count")
    private Integer hitCount = 0;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
