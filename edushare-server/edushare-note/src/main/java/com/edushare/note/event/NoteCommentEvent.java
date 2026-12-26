package com.edushare.note.event;

/**
 * 笔记新评论事件。
 *
 * 评论服务在评论插入后发布本事件；通知模块监听该事件，给笔记插眼者生成站内提醒，
 * 从而避免 edushare-note 直接依赖 edushare-notification 形成模块耦合。
 */
public class NoteCommentEvent {

    private final Long actorId;
    private final Long noteId;
    private final Long commentId;
    private final String content;

    public NoteCommentEvent(Long actorId, Long noteId, Long commentId, String content) {
        this.actorId = actorId;
        this.noteId = noteId;
        this.commentId = commentId;
        this.content = content;
    }

    public Long getActorId() {
        return actorId;
    }

    public Long getNoteId() {
        return noteId;
    }

    public Long getCommentId() {
        return commentId;
    }

    public String getContent() {
        return content;
    }
}
