package com.edushare.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.edushare.common.event.NoteAnalyzedEvent;
import com.edushare.ai.dto.NoteAnalysisResult;
import com.edushare.ai.entity.AiAnalysisTask;
import com.edushare.ai.entity.AiNoteEvaluation;
import com.edushare.ai.mapper.AiAnalysisTaskMapper;
import com.edushare.ai.mapper.AiNoteEvaluationMapper;
import com.edushare.ai.provider.AiProvider;
import com.edushare.ai.service.AiAnalysisTaskExecutor;
import com.edushare.ai.service.AiContentRecordService;
import com.edushare.course.entity.EduCourse;
import com.edushare.course.entity.EduCourseOffering;
import com.edushare.course.mapper.EduCourseMapper;
import com.edushare.course.mapper.EduCourseOfferingMapper;
import com.edushare.note.entity.EduNote;
import com.edushare.note.entity.EduNoteVersion;
import com.edushare.note.mapper.EduNoteMapper;
import com.edushare.note.mapper.EduNoteVersionMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * AI 异步任务执行器（MVP：Spring @Async + 任务表）。
 * 负责取笔记内容 → 调用 AiProvider → 结构化结果落 ai_note_evaluation → 更新任务状态。
 */
@Service
public class AiAnalysisTaskExecutorImpl implements AiAnalysisTaskExecutor {

    private static final Logger log = LoggerFactory.getLogger(AiAnalysisTaskExecutorImpl.class);

    /** 最大重试次数，超过后不再重跑，防止无限重试消耗 AI 配额 */
    private static final int MAX_RETRY = 3;

    private final AiAnalysisTaskMapper taskMapper;
    private final AiNoteEvaluationMapper evaluationMapper;
    private final EduNoteMapper noteMapper;
    private final EduNoteVersionMapper noteVersionMapper;
    private final EduCourseOfferingMapper offeringMapper;
    private final EduCourseMapper courseMapper;
    private final AiProvider aiProvider;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final AiContentRecordService recordService;

    public AiAnalysisTaskExecutorImpl(AiAnalysisTaskMapper taskMapper,
                                      AiNoteEvaluationMapper evaluationMapper,
                                      EduNoteMapper noteMapper,
                                      EduNoteVersionMapper noteVersionMapper,
                                      EduCourseOfferingMapper offeringMapper,
                                      EduCourseMapper courseMapper,
                                      AiProvider aiProvider,
                                      ObjectMapper objectMapper,
                                      ApplicationEventPublisher eventPublisher,
                                      AiContentRecordService recordService) {
        this.taskMapper = taskMapper;
        this.evaluationMapper = evaluationMapper;
        this.noteMapper = noteMapper;
        this.noteVersionMapper = noteVersionMapper;
        this.offeringMapper = offeringMapper;
        this.courseMapper = courseMapper;
        this.aiProvider = aiProvider;
        this.objectMapper = objectMapper;
        this.eventPublisher = eventPublisher;
        this.recordService = recordService;
    }

    @Override
    @Async
    public void execute(Long taskId) {
        AiAnalysisTask task = taskMapper.selectById(taskId);
        if (task == null || "SUCCESS".equals(task.getStatus())) {
            return; // 任务不存在或已完成，幂等跳过
        }

        task.setStatus("PROCESSING");
        task.setLastRunAt(LocalDateTime.now());
        taskMapper.updateById(task);

        try {
            EduNote note = noteMapper.selectById(task.getNoteId());
            if (note == null) {
                throw new IllegalStateException("笔记不存在，无法分析");
            }
            // 按任务记录的版本号取不可变快照，避免用户提交后立即改笔记导致"分析 V2 却记为 V1"
            String analysisContent;
            EduNoteVersion snapshot = noteVersionMapper.selectOne(new LambdaQueryWrapper<EduNoteVersion>()
                    .eq(EduNoteVersion::getNoteId, task.getNoteId())
                    .eq(EduNoteVersion::getVersion, task.getNoteVersion()));
            if (snapshot != null && snapshot.getContentSnapshot() != null) {
                analysisContent = snapshot.getContentSnapshot();
            } else {
                // 老任务没有对应版本快照，回退到当前笔记内容，向前兼容，不中断分析
                log.warn("AI 分析任务 {} 未找到笔记 {} 的版本 {} 快照，回退使用当前笔记内容",
                        taskId, task.getNoteId(), task.getNoteVersion());
                analysisContent = note.getContent();
            }
            // offeringId 为空（V6 其它笔记）时跳过课程名解析， courseName 传 null
            String courseName = note.getOfferingId() == null ? null : resolveCourseName(note.getOfferingId());
            NoteAnalysisResult result = aiProvider.analyze(analysisContent, courseName, null);
            saveEvaluation(task, note, result);
            // V9 留痕：结果落库后记录用户维度 AI 内容（userId 取笔记拥有者；失败静默，不影响主流程）
            try {
                Long recordUserId = note.getUserId();
                if (recordUserId != null) {
                    String recordTitle = note.getTitle() == null || note.getTitle().isBlank()
                            ? "笔记分析" : note.getTitle();
                    String resultSummary = result == null ? null : result.getSummary();
                    recordService.record(recordUserId, "NOTE_ANALYZE", recordTitle,
                            clip(resultSummary, 80), result == null ? null : result.getModelName());
                }
            } catch (Exception ignored) {
                // 记录失败不影响分析主流程
            }
            // 发布分析完成事件，由 knowledge 模块把 AI 知识点沉淀到知识库（事件解耦，避免模块循环依赖）
            Long courseId = note.getOfferingId() == null ? null : resolveCourseId(note.getOfferingId());
            eventPublisher.publishEvent(new NoteAnalyzedEvent(
                    note.getId(), note.getOfferingId(), courseId, extractPointNames(result)));

            task.setStatus("SUCCESS");
            task.setErrorMsg(null);
            taskMapper.updateById(task);
        } catch (Exception e) {
            task.setStatus("FAILED");
            task.setErrorMsg(truncate(e.getMessage()));
            task.setRetryCount((task.getRetryCount() == null ? 0 : task.getRetryCount()) + 1);
            taskMapper.updateById(task);
        }
    }

    @Override
    public void retryFailed(Long taskId) {
        AiAnalysisTask task = taskMapper.selectById(taskId);
        if (task == null || !"FAILED".equals(task.getStatus())) {
            return;
        }
        if ((task.getRetryCount() == null ? 0 : task.getRetryCount()) >= MAX_RETRY) {
            task.setErrorMsg("重试次数已达上限(" + MAX_RETRY + ")，请新建笔记后重试");
            taskMapper.updateById(task);
            return;
        }
        task.setStatus("WAITING");
        taskMapper.updateById(task);
        execute(taskId);
    }

    private void saveEvaluation(AiAnalysisTask task, EduNote note, NoteAnalysisResult result)
            throws JsonProcessingException {
        AiNoteEvaluation evaluation = new AiNoteEvaluation();
        evaluation.setNoteId(note.getId());
        evaluation.setNoteVersion(task.getNoteVersion());
        evaluation.setCompletenessScore(toDecimal(result.getCompleteness()));
        evaluation.setAccuracyScore(toDecimal(result.getAccuracy()));
        evaluation.setLogicScore(toDecimal(result.getLogic()));
        evaluation.setResultJson(objectMapper.writeValueAsString(result));
        evaluation.setModelName(result.getModelName());
        evaluation.setModelVersion(result.getModelVersion());
        evaluation.setStatus("SUCCESS");
        evaluationMapper.insert(evaluation);
    }

    private String resolveCourseName(Long offeringId) {
        if (offeringId == null) {
            return null;
        }
        EduCourseOffering offering = offeringMapper.selectById(offeringId);
        if (offering == null || offering.getCourseId() == null) {
            return null;
        }
        EduCourse course = courseMapper.selectById(offering.getCourseId());
        return course == null ? null : course.getCourseName();
    }

    private Long resolveCourseId(Long offeringId) {
        if (offeringId == null) {
            return null;
        }
        EduCourseOffering offering = offeringMapper.selectById(offeringId);
        return offering == null ? null : offering.getCourseId();
    }

    /** 提取 AI 分析结果中的知识点名称（去空、去重、限长，避免脏数据进入知识库）。 */
    private List<String> extractPointNames(NoteAnalysisResult result) {
        if (result == null || result.getKnowledgePoints() == null) {
            return List.of();
        }
        return result.getKnowledgePoints().stream()
                .map(NoteAnalysisResult.KnowledgePointResult::getName)
                .filter(n -> n != null && !n.isBlank())
                .map(String::trim)
                .distinct()
                .limit(30)
                .collect(Collectors.toList());
    }

    private static BigDecimal toDecimal(Integer value) {
        return value == null ? null : BigDecimal.valueOf(value);
    }

    private static String truncate(String message) {
        if (message == null) {
            return "未知错误";
        }
        return message.length() > 1000 ? message.substring(0, 1000) : message;
    }

    /** 摘要截取，null 原样返回 */
    private static String clip(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() > max ? text.substring(0, max) : text;
    }
}
