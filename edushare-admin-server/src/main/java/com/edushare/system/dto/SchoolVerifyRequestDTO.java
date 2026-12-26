package com.edushare.system.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 管理端：新学校待核验申请 */
@Data
public class SchoolVerifyRequestDTO {
    private Long id;
    private String schoolName;
    private Long userId;
    private String status;
    private String reason;
    private LocalDateTime createdAt;
    private LocalDateTime auditedAt;
    private Long schoolId;
    private String realName;
    private String reportImageUrl;
    private String schoolNameRaw;
}
