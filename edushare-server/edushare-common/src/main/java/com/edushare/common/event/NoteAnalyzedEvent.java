package com.edushare.common.event;

import java.util.List;

/**
 * 笔记 AI 分析完成事件：用于把 AI 提取的知识点沉淀到公共知识库。
 * 放在 common 模块，使 ai（发布方）与 knowledge（订阅方）解耦，不产生模块循环依赖。
 */
public class NoteAnalyzedEvent {

    private final Long noteId;
    private final Long offeringId;
    private final Long courseId;
    /** AI 提取的知识点名称列表（已去空、去重由订阅方处理） */
    private final List<String> knowledgePointNames;

    public NoteAnalyzedEvent(Long noteId, Long offeringId, Long courseId, List<String> knowledgePointNames) {
        this.noteId = noteId;
        this.offeringId = offeringId;
        this.courseId = courseId;
        this.knowledgePointNames = knowledgePointNames;
    }

    public Long getNoteId() {
        return noteId;
    }

    public Long getOfferingId() {
        return offeringId;
    }

    public Long getCourseId() {
        return courseId;
    }

    public List<String> getKnowledgePointNames() {
        return knowledgePointNames;
    }
}
