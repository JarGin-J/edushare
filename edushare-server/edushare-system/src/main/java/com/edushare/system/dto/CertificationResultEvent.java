package com.edushare.system.dto;

/**
 * 学校认证状态变更事件（C 端与 B 端均可发布，仅 notification 模块监听，避免循环依赖）。
 * status: PENDING 正在审核 / CERTIFIED 认证成功 / REJECTED 认证驳回
 */
public class CertificationResultEvent {
    private final Long userId;
    private final String status;
    private final String reason;

    public CertificationResultEvent(Long userId, String status, String reason) {
        this.userId = userId;
        this.status = status;
        this.reason = reason;
    }

    public Long getUserId() { return userId; }
    public String getStatus() { return status; }
    public String getReason() { return reason; }
}
