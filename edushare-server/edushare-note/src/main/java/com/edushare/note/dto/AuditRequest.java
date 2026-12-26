package com.edushare.note.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** 笔记分享审核请求 */
@Schema(description = "笔记分享审核请求")
public class AuditRequest {

    @NotNull(message = "笔记 ID 不能为空")
    @Schema(description = "待审核笔记 ID")
    private Long noteId;

    @NotNull(message = "审核结论不能为空")
    @Schema(description = "APPROVED 通过 / REJECTED 驳回")
    private String decision;

    @NotNull(message = "审核来源不能为空")
    @Schema(description = "MANUAL 人工 / SYSTEM 系统 / AI 智能")
    private String source;

    @Schema(description = "审核说明（可选）")
    private String reason;

    public Long getNoteId() { return noteId; }
    public void setNoteId(Long noteId) { this.noteId = noteId; }
    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
