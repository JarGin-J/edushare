package com.edushare.knowledge.service;

import com.edushare.common.page.PageResult;
import com.edushare.knowledge.dto.KnowledgeQueryRequest;
import com.edushare.knowledge.entity.EduKnowledgeContent;
import java.util.List;

/** 长期知识库业务契约（FR-048~FR-055） */
public interface KnowledgeService {
    /** FR-051/FR-052 跨学期、分类检索 */
    PageResult<EduKnowledgeContent> search(KnowledgeQueryRequest request);
    /** FR-048/FR-049 合规内容入库（默认长期保存） */
    EduKnowledgeContent ingestFromNote(Long noteId);
    /** 知识详情 */
    EduKnowledgeContent getDetail(Long id);
    /** FR-050 关联知识（含跨课程知识点） */
    List<EduKnowledgeContent> listRelated(Long knowledgePointId);
    /** FR-054 合规处置：冻结/下架/删除，保留处置记录 */
    /** 内容合规处置（仅管理员）：FREEZE / UNFREEZE(RESTORE) / REMOVE 逻辑移除 */
    void dispose(Long operatorId, Long id, String action);
    /** AI 分析完成后，把提取的知识点沉淀到知识库并建立笔记-知识点关联（幂等） */
    void ingestKnowledgePoints(Long noteId, Long courseId, List<String> pointNames);
    /** 知识点列表（按课程，courseId 为 null 时返回全部） */
    List<com.edushare.course.entity.EduKnowledgePoint> listKnowledgePoints(Long courseId);
}
