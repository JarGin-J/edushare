package com.edushare.notification.listener;

import com.edushare.note.event.NoteCommentEvent;
import com.edushare.notification.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 插眼笔记有新评论提醒：监听笔记模块发布的新评论事件。
 * AFTER_COMMIT 保证评论已提交；失败只记日志，不影响评论主流程。
 */
@Component
public class NoteCommentNotifyListener {

    private static final Logger log = LoggerFactory.getLogger(NoteCommentNotifyListener.class);

    private final NotificationService notificationService;

    public NoteCommentNotifyListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNoteComment(NoteCommentEvent event) {
        try {
            notificationService.onNewComment(event.getActorId(), event.getNoteId(),
                    event.getCommentId(), event.getContent());
        } catch (Exception e) {
            log.warn("插眼评论提醒生成失败, noteId={}, 不影响评论结果", event.getNoteId(), e);
        }
    }
}
