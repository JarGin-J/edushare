package com.edushare.notification.listener;

import com.edushare.note.entity.EduNote;
import com.edushare.note.event.NoteApprovedEvent;
import com.edushare.note.mapper.EduNoteMapper;
import com.edushare.notification.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 关注用户发布笔记提醒：复用笔记审核通过事件。
 * 审核事务提交后，取到笔记作者（发布者），给所有关注该作者的用户生成一条未读提醒。
 * 与知识库入库监听器各自独立监听同一事件，互不影响；失败只记日志，不影响审核结果。
 */
@Component
public class NoteApprovedNotifyListener {

    private static final Logger log = LoggerFactory.getLogger(NoteApprovedNotifyListener.class);

    private final NotificationService notificationService;
    private final EduNoteMapper noteMapper;

    public NoteApprovedNotifyListener(NotificationService notificationService, EduNoteMapper noteMapper) {
        this.notificationService = notificationService;
        this.noteMapper = noteMapper;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNoteApproved(NoteApprovedEvent event) {
        try {
            EduNote note = noteMapper.selectById(event.getNoteId());
            if (note == null || note.getUserId() == null) {
                return;
            }
            notificationService.onNotePublished(note.getUserId(), note.getId());
            log.info("关注发布提醒已生成, noteId={}, authorId={}", note.getId(), note.getUserId());
        } catch (Exception e) {
            log.warn("关注发布提醒生成失败, noteId={}, 不影响审核结果", event.getNoteId(), e);
        }
    }
}
