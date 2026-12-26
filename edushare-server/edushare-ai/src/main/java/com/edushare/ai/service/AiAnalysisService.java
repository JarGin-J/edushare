package com.edushare.ai.service;

import com.edushare.ai.dto.AiDiagnosisRequest;
import com.edushare.ai.dto.AiDiagnosisResponse;
import com.edushare.ai.dto.AnalyzeResponse;
import com.edushare.ai.dto.CourseInsight;
import com.edushare.ai.dto.CourseNoteSummaryResponse;
import com.edushare.ai.dto.NoteAnalysisResult;
import com.edushare.ai.dto.PersonalReport;
import com.edushare.ai.entity.AiAnalysisTask;

/** AI 分析业务契约（FR-029~FR-047） */
public interface AiAnalysisService {
    /** FR-036 发起异步分析，创建任务并返回 taskId（同一版本笔记避免重复分析） */
    AnalyzeResponse submitAnalyze(Long userId, Long noteId);
    /** 查询分析任务状态（仅任务所属笔记的拥有者或可读者可查） */
    AiAnalysisTask getTask(Long userId, Long taskId);
    /** FR-035 获取单篇笔记的结构化分析报告 */
    NoteAnalysisResult getNoteResult(Long userId, Long noteId);
    /** FR-037~FR-040 个人学习报告 */
    PersonalReport getPersonalReport(Long userId);
    /** FR-041~FR-047 课程群体报告（匿名聚合 + 最低样本量 + 样本量说明） */
    CourseInsight getCourseInsight(Long userId, Long offeringId);
    /** 按需生成 AI 学习诊断（个人/课程），带进程内 TTL 缓存 */
    AiDiagnosisResponse generateDiagnosis(Long userId, AiDiagnosisRequest request);
    /** 课程笔记 AI 一键总结（复用内容缓存持久化） */
    CourseNoteSummaryResponse summarizeCourseNotes(Long userId, Long offeringId);
}
