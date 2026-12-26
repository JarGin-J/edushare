package com.edushare.system.dto;

import lombok.Data;

/** 管理端审核新学校核验申请 */
@Data
public class SchoolVerifyAuditRequest {
    private Long requestId;
    /** APPROVED 通过（创建学校）/ REJECTED 驳回 */
    private String decision;
    private String reason;
}
