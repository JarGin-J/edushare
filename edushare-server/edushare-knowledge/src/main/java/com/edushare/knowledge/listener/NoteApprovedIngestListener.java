package com.edushare.knowledge.listener;

import com.edushare.knowledge.service.KnowledgeService;
import com.edushare.note.event.NoteApprovedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 笔记审核通过后自动入库（FR-048）。
 *
 * 用 AFTER_COMMIT：审核事务提交后再执行，保证能读到已提交的 APPROVED 状态；
 * 自动入库是增强动作，失败只记日志，不影响已经完成的审核结果。
 * ingestFromNote 内部按 sourceNoteId 幂等，重复事件不会重复入库。
 */
@Component
public class NoteApprovedIngestListener {

    private static final Logger log = LoggerFactory.getLogger(NoteApprovedIngestListener.class);

    private final KnowledgeService knowledgeService;

    public NoteApprovedIngestListener(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNoteApproved(NoteApprovedEvent event) {
        try {
            knowledgeService.ingestFromNote(event.getNoteId());
            log.info("笔记审核通过后自动入库成功, noteId={}", event.getNoteId());
        } catch (Exception e) {
            log.warn("笔记审核通过后自动入库失败, noteId={}, 不影响审核结果", event.getNoteId(), e);
        }
    }
}
