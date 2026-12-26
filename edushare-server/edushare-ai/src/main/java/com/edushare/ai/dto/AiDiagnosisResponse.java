package com.edushare.ai.dto;

import lombok.Data;

@Data
public class AiDiagnosisResponse {
    private String diagnosis;   // 叙述性学习诊断（2-4句）
    private String advice;      // 薄弱点专项建议（2-4条，换行分隔）
    private String modelName;   // 模型留痕
    private Boolean cached;     // 是否命中缓存
}
