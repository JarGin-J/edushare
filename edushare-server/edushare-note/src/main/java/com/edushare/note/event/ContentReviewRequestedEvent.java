package com.edushare.note.event;

/**
 * UGC 内容提交审核请求事件。
 *
 * 笔记分享 / 校园帖发布后发布本事件，由 AI 模块的异步监听器消费：
 * AI 先自动判定，判不准（或异常）才送入 Redis 人工审核队列。
 * 事件类放在 note 模块，ai 模块依赖 note，因此 ai 可监听而不产生循环依赖。
 */
public class ContentReviewRequestedEvent {

    /** NOTE_SHARE 笔记分享 / CAMPUS_POST 校园帖 */
    private final String type;
    /** 业务主体 ID（笔记 ID 或帖子 ID） */
    private final Long bizId;

    public ContentReviewRequestedEvent(String type, Long bizId) {
        this.type = type;
        this.bizId = bizId;
    }

    public String getType() {
        return type;
    }

    public Long getBizId() {
        return bizId;
    }
}
