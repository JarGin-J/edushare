package com.edushare.system.dto;

/** 头像 AI 审核结果事件：system 发布，notification 监听并生成站内信+推送。 */
public class AvatarReviewResultEvent {
    private final Long userId;
    private final String decision; // PENDING / APPROVED / REJECTED
    private final String reason;
    public AvatarReviewResultEvent(Long userId, String decision, String reason) {
        this.userId = userId;
        this.decision = decision;
        this.reason = reason;
    }
    public Long getUserId() { return userId; }
    public String getDecision() { return decision; }
    public String getReason() { return reason; }
}
