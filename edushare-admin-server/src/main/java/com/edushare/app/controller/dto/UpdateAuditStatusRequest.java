package com.edushare.app.controller.dto;

/** PUT /admin/notes/{id}/audit-status 请求体：手动修改笔记审核状态。 */
public class UpdateAuditStatusRequest {
    private String auditStatus;
    private String reason;

    public String getAuditStatus() { return auditStatus; }
    public void setAuditStatus(String auditStatus) { this.auditStatus = auditStatus; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
