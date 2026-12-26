package com.edushare.note.event;

/**
 * UGC 审核结果事件：AI 或人工审核给出结论后发布，通知模块监听并给作者发站内信+推送。
 * 事件类放在 note 模块，ai / notification 模块均依赖 note，避免循环依赖。
 */
public class ContentReviewResultEvent {
    /** NOTE_SHARE 笔记分享 / CAMPUS_POST 校园帖 */
    private final String type;
    private final Long bizId;
    /** 内容作者（通知接收者） */
    private final Long authorId;
    /** 内容标题 */
    private final String title;
    /** APPROVED 通过 / REJECTED 驳回 */
    private final String decision;
    /** 审核理由（可选） */
    private final String reason;

    public ContentReviewResultEvent(String type, Long bizId, Long authorId, String title, String decision, String reason) {
        this.type = type;
        this.bizId = bizId;
        this.authorId = authorId;
        this.title = title;
        this.decision = decision;
        this.reason = reason;
    }

    public String getType() { return type; }
    public Long getBizId() { return bizId; }
    public Long getAuthorId() { return authorId; }
    public String getTitle() { return title; }
    public String getDecision() { return decision; }
    public String getReason() { return reason; }
}
