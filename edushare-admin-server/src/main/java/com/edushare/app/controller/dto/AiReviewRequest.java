package com.edushare.app.controller.dto;

/** POST /ai-review 请求体。 */
public class AiReviewRequest {

    /** 审核类型：NOTE / CAMPUS_POST 等（当前实现对笔记审核）。 */
    private String type;
    private Long noteId;

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public Long getNoteId() { return noteId; }
    public void setNoteId(Long noteId) { this.noteId = noteId; }
}
