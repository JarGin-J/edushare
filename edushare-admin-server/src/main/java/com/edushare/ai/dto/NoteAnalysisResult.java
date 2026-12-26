package com.edushare.ai.dto;

import lombok.Data;
import java.util.List;

/**
 * 单篇笔记结构化分析结果，对应设计文档 7.3 的 JSON 契约。
 * 分数与置信度均为模型辅助评价，不代表真实掌握程度。
 */
@Data
public class NoteAnalysisResult {
    private String summary;
    private Integer completeness;
    private Integer accuracy;
    private Integer logic;
    private List<KnowledgePointResult> knowledgePoints;
    private List<PossibleError> possibleErrors;
    private List<String> suggestions;
    /** 分析时间 */
    private String analyzedAt;
    /** 模型名称与版本 */
    private String modelName;
    private String modelVersion;
    /** Token 用量统计（来自 DeepSeek 响应 usage，随结果留痕） */
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer totalTokens;

    @Data
    public static class KnowledgePointResult {
        private String name;
        private Integer coverage;
        private Double confidence;
        private String evidence;
    }

    @Data
    public static class PossibleError {
        private String content;
        private String reason;
        private String suggestion;
    }
}
