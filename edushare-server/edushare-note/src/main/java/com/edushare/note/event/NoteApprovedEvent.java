package com.edushare.note.event;

/**
 * 笔记审核通过事件。
 *
 * 审核服务在 NOTE_SHARE 审核结论为 APPROVED 时发布本事件；
 * 知识库模块监听该事件并在事务提交后自动入库，从而避免
 * edushare-note 直接依赖 edushare-knowledge 形成循环依赖。
 */
public class NoteApprovedEvent {

    private final Long noteId;

    public NoteApprovedEvent(Long noteId) {
        this.noteId = noteId;
    }

    public Long getNoteId() {
        return noteId;
    }
}
