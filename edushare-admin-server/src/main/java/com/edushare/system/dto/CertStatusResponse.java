package com.edushare.system.dto;

import lombok.Data;

/** 当前用户/待审核用户的认证状态（供我的页面小标与管理员列表） */
@Data
public class CertStatusResponse {
    private Long userId;
    private String username;
    private String certStatus;
    private String certRealName;
    private Long certSchoolId;
    private String certSchoolName;
    private String certReason;
    /** 学信网在线验证报告截图 URL（人工审核页展示） */
    private String certReportImageUrl;
}
