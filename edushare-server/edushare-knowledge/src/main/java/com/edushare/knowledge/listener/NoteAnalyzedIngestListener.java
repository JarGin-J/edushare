package com.edushare.knowledge.listener;

import com.edushare.common.event.NoteAnalyzedEvent;
import com.edushare.knowledge.service.KnowledgeService;
import com.edushare.note.entity.EduNote;
import com.edushare.note.mapper.EduNoteMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.context.event.EventListener;

/**
 * AI 笔记分析完成后，把提取的知识点沉淀到公共知识库（阶段四）。
 *
 * 用普通 @EventListener：AI 任务执行器无事务包裹，分析结果的 evaluation 已落库后再发布事件，
 * 此处只做知识点沉淀增强，失败只记日志，不影响已完成的 AI 分析任务状态。
 * ingestKnowledgePoints 内部按 (courseId, name) 与 (noteId, pointId) 幂等，重复事件不会重复沉淀。
 */
@Component
public class NoteAnalyzedIngestListener {

    private static final Logger log = LoggerFactory.getLogger(NoteAnalyzedIngestListener.class);

    private final KnowledgeService knowledgeService;
    private final EduNoteMapper noteMapper;

    public NoteAnalyzedIngestListener(KnowledgeService knowledgeService, EduNoteMapper noteMapper) {
        this.knowledgeService = knowledgeService;
        this.noteMapper = noteMapper;
    }

    @EventListener
    public void onNoteAnalyzed(NoteAnalyzedEvent event) {
        if (event == null || event.getNoteId() == null) {
            return;
        }
        try {
            // 隐私治理：只有公开且审核通过的笔记，其 AI 知识点才进入公共知识库；
            // 私有笔记/草稿/待审核笔记的分析结果不得污染公共知识体系。
            EduNote note = noteMapper.selectById(event.getNoteId());
            if (note == null || !"SHARED".equalsIgnoreCase(note.getVisibility())
                    || !"APPROVED".equalsIgnoreCase(note.getAuditStatus())
                    || (note.getDeleted() != null && note.getDeleted() == 1)) {
                log.info("笔记未公开或未审核通过，跳过公共知识沉淀, noteId={}", event.getNoteId());
                return;
            }
            knowledgeService.ingestKnowledgePoints(
                    event.getNoteId(), event.getCourseId(), event.getKnowledgePointNames());
            log.info("AI 分析知识点沉淀成功, noteId={}, 知识点数={}",
                    event.getNoteId(),
                    event.getKnowledgePointNames() == null ? 0 : event.getKnowledgePointNames().size());
        } catch (Exception e) {
            log.warn("AI 分析知识点沉淀失败, noteId={}, 不影响分析结果", event.getNoteId(), e);
        }
    }
}
