package com.edushare.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * AI 笔记分析结果表 ai_note_evaluation。
 * resultJson 保存完整的 NoteAnalysisResult（结构化 JSON），三个分数单独列存便于检索统计。
 */
@Data
@TableName("ai_note_evaluation")
public class AiNoteEvaluation {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("note_id")
    private Long noteId;
    @TableField("note_version")
    private Integer noteVersion;
    @TableField("completeness_score")
    private BigDecimal completenessScore;
    @TableField("accuracy_score")
    private BigDecimal accuracyScore;
    @TableField("logic_score")
    private BigDecimal logicScore;
    /** 完整结构化分析结果（设计文档 7.3 JSON 契约） */
    @TableField("result_json")
    private String resultJson;
    @TableField("model_name")
    private String modelName;
    @TableField("model_version")
    private String modelVersion;
    private String status;
    @TableField("created_at")
    private LocalDateTime createdAt;
}
