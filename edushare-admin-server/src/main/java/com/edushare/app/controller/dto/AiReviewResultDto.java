package com.edushare.app.controller.dto;

/** AI 预审核结果。 */
public class AiReviewResultDto {

    /** PASS / REJECT / MANUAL_REVIEW。 */
    private String decision;
    private String reason;

    public AiReviewResultDto() { }

    public AiReviewResultDto(String decision, String reason) {
        this.decision = decision;
        this.reason = reason;
    }

    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
