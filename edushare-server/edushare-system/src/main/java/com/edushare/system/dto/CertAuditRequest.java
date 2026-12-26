package com.edushare.system.dto;

import lombok.Data;

/** 管理员审核学校认证请求 */
@Data
public class CertAuditRequest {
    /** 待审核用户 ID */
    private Long userId;
    /** 审核结论：APPROVED 通过 / REJECTED 驳回 */
    private String decision;
    /** 驳回原因（decision=REJECTED 时可填） */
    private String reason;
}
