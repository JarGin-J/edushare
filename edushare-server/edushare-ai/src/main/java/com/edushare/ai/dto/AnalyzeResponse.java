package com.edushare.ai.dto;

import lombok.Data;

/** POST /api/v1/ai/notes/{id}/analyze 提交分析后的响应 */
@Data
public class AnalyzeResponse {
    private Long taskId;
    /** WAITING / PROCESSING / SUCCESS / FAILED */
    private String status;
}
