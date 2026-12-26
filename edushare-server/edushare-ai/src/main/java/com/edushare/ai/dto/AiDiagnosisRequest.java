package com.edushare.ai.dto;

import lombok.Data;

@Data
public class AiDiagnosisRequest {
    private String reportType;  // "PERSONAL" 或 "COURSE"
    private Long courseId;      // COURSE 时必填（offeringId）
}
