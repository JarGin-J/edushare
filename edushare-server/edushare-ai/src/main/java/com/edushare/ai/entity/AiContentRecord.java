package com.edushare.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 生成内容用户维度记录表 ai_content_record（V9 迁移）。
 * 与全局去重缓存 ai_generated_content 不同，本表按用户记录"生成过哪些 AI 内容"，供归纳展示。
 */
@Data
@TableName("ai_content_record")
public class AiContentRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    /** 生成用户 ID（智学汇用户） */
    @TableField("user_id")
    private Long userId;
    /** 场景：NOTE_ANALYZE / AI_CHAT / REPORT_DIAGNOSIS / COURSE_NOTE_SUMMARY */
    private String scene;
    /** 归纳标题（笔记名/课程名/问题摘要） */
    private String title;
    /** AI 生成内容摘要（截取，控制长度） */
    @TableField("content_summary")
    private String contentSummary;
    /** 生成模型 */
    @TableField("model_name")
    private String modelName;
    /** 生成时间 */
    @TableField("created_at")
    private LocalDateTime createdAt;
}
