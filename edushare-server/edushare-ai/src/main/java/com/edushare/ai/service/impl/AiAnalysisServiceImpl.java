package com.edushare.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.edushare.ai.dto.AiDiagnosisRequest;
import com.edushare.ai.dto.AiDiagnosisResponse;
import com.edushare.ai.dto.AnalyzeResponse;
import com.edushare.ai.dto.CourseInsight;
import com.edushare.ai.dto.CourseNoteSummaryResponse;
import com.edushare.ai.dto.NoteAnalysisResult;
import com.edushare.ai.dto.PersonalReport;
import com.edushare.ai.dto.StatPoint;
import com.edushare.ai.entity.AiAnalysisTask;
import com.edushare.ai.entity.AiCourseInsight;
import com.edushare.ai.entity.AiNoteEvaluation;
import com.edushare.ai.mapper.AiAnalysisTaskMapper;
import com.edushare.ai.mapper.AiCourseInsightMapper;
import com.edushare.ai.mapper.AiNoteEvaluationMapper;
import com.edushare.ai.provider.AiProvider;
import com.edushare.ai.service.AiAnalysisService;
import com.edushare.ai.service.AiAnalysisTaskExecutor;
import com.edushare.ai.service.AiContentRecordService;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.course.entity.EduCourseMember;
import com.edushare.course.mapper.EduCourseMemberMapper;
import com.edushare.note.entity.EduNote;
import com.edushare.note.entity.EduNoteFavorite;
import com.edushare.note.mapper.EduNoteMapper;
import com.edushare.note.mapper.EduNoteFavoriteMapper;
import com.edushare.system.entity.EduUserBehavior;
import com.edushare.system.mapper.EduUserBehaviorMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * AI 分析业务实现（FR-029~FR-047）。
 * 分数与置信度均来自模型辅助评价，报告一律附免责声明；群体报告按最低样本量脱敏。
 */
@Service
public class AiAnalysisServiceImpl implements AiAnalysisService {

    /** WAITING/PROCESSING 超过该分钟数视为卡死，可被重置重跑 */
    private static final int TASK_STUCK_MINUTES = 10;

    private final AiAnalysisTaskMapper taskMapper;
    private final AiNoteEvaluationMapper evaluationMapper;
    private final AiCourseInsightMapper insightMapper;
    private final EduNoteMapper noteMapper;
    private final EduNoteFavoriteMapper favoriteMapper;
    private final EduUserBehaviorMapper behaviorMapper;
    private final EduCourseMemberMapper memberMapper;
    private final AiAnalysisTaskExecutor taskExecutor;
    private final AiProvider aiProvider;
    private final com.edushare.ai.service.AiContentCacheService contentCache;
    private final ObjectMapper objectMapper;
    private final AiContentRecordService recordService;

    @Value("${edushare.ai.min-participants:5}")
    private int minParticipants;

    public AiAnalysisServiceImpl(AiAnalysisTaskMapper taskMapper,
                                 AiNoteEvaluationMapper evaluationMapper,
                                 AiCourseInsightMapper insightMapper,
                                 EduNoteMapper noteMapper,
                                 EduCourseMemberMapper memberMapper,
                                 EduNoteFavoriteMapper favoriteMapper,
                                 EduUserBehaviorMapper behaviorMapper,
                                 AiAnalysisTaskExecutor taskExecutor,
                                 AiProvider aiProvider,
                                 com.edushare.ai.service.AiContentCacheService contentCache,
                                 ObjectMapper objectMapper,
                                 AiContentRecordService recordService) {
        this.taskMapper = taskMapper;
        this.evaluationMapper = evaluationMapper;
        this.insightMapper = insightMapper;
        this.noteMapper = noteMapper;
        this.favoriteMapper = favoriteMapper;
        this.behaviorMapper = behaviorMapper;
        this.memberMapper = memberMapper;
        this.taskExecutor = taskExecutor;
        this.aiProvider = aiProvider;
        this.contentCache = contentCache;
        this.objectMapper = objectMapper;
        this.recordService = recordService;
    }

    @Override
    public AnalyzeResponse submitAnalyze(Long userId, Long noteId) {
        EduNote note = requireReadableNote(userId, noteId);
        int version = note.getCurrentVersion() == null ? 1 : note.getCurrentVersion();

        // 同一版本笔记避免重复分析：已有未失败任务则直接复用
        List<AiAnalysisTask> existing = taskMapper.selectList(new LambdaQueryWrapper<AiAnalysisTask>()
                .eq(AiAnalysisTask::getNoteId, noteId)
                .eq(AiAnalysisTask::getNoteVersion, version)
                .ne(AiAnalysisTask::getStatus, "FAILED")
                .orderByDesc(AiAnalysisTask::getId));
        // 卡死补偿：WAITING/PROCESSING 超过阈值仍无结果（如进程重启、线程池拒绝），
        // 重置为 FAILED，避免后续提交永远复用这个拿不到结果的卡死任务。
        LocalDateTime stuckBefore = LocalDateTime.now().minusMinutes(TASK_STUCK_MINUTES);
        for (AiAnalysisTask t : existing) {
            if (("WAITING".equals(t.getStatus()) || "PROCESSING".equals(t.getStatus()))
                    && isStuck(t, stuckBefore)) {
                t.setStatus("FAILED");
                t.setErrorMsg("任务超时未完成，已重置，请重新提交");
                taskMapper.updateById(t);
            }
        }
        List<AiAnalysisTask> reusable = taskMapper.selectList(new LambdaQueryWrapper<AiAnalysisTask>()
                .eq(AiAnalysisTask::getNoteId, noteId)
                .eq(AiAnalysisTask::getNoteVersion, version)
                .ne(AiAnalysisTask::getStatus, "FAILED")
                .orderByDesc(AiAnalysisTask::getId));
        if (!reusable.isEmpty()) {
            return toAnalyzeResponse(reusable.get(0));
        }

        AiAnalysisTask task = new AiAnalysisTask();
        task.setTaskKey("AI-" + noteId + "-V" + version + "-" + System.currentTimeMillis());
        task.setNoteId(noteId);
        task.setNoteVersion(version);
        task.setStatus("WAITING");
        task.setRetryCount(0);
        task.setCreatedAt(LocalDateTime.now());
        taskMapper.insert(task);

        taskExecutor.execute(task.getId());
        // 行为埋点：AI 分析提交成功（失败静默，不影响主流程）
        recordAnalyzeBehavior(userId, noteId);
        return toAnalyzeResponse(task);
    }

    @Override
    public AiAnalysisTask getTask(Long userId, Long taskId) {
        AiAnalysisTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.AI_TASK_NOT_FOUND);
        }
        // 归属校验：仅笔记拥有者或可读共享笔记者能查看任务详情，防止遍历 taskId 窥探他人任务
        requireReadableNote(userId, task.getNoteId());
        return task;
    }

    @Override
    public NoteAnalysisResult getNoteResult(Long userId, Long noteId) {
        requireReadableNote(userId, noteId);
        AiNoteEvaluation evaluation = evaluationMapper.selectOne(new LambdaQueryWrapper<AiNoteEvaluation>()
                .eq(AiNoteEvaluation::getNoteId, noteId)
                .eq(AiNoteEvaluation::getStatus, "SUCCESS")
                .orderByDesc(AiNoteEvaluation::getId)
                .last("LIMIT 1"));
        if (evaluation == null || evaluation.getResultJson() == null) {
            throw new BizException(ErrorCode.AI_TASK_NOT_FOUND, "尚未生成该笔记的分析结果");
        }
        try {
            return objectMapper.readValue(evaluation.getResultJson(), NoteAnalysisResult.class);
        } catch (Exception e) {
            throw new BizException(ErrorCode.AI_ANALYSIS_FAILED, "分析结果解析失败");
        }
    }

    @Override
    public PersonalReport getPersonalReport(Long userId) {
        List<EduNote> notes = noteMapper.selectList(new LambdaQueryWrapper<EduNote>()
                .eq(EduNote::getUserId, userId));
        PersonalReport report = new PersonalReport();
        report.setTotalNotes(notes.size());

        // 真实学习行为：统计该用户的笔记浏览次数（客观计数，不推断掌握程度）
        // 迁移未执行时表可能缺失，失败时归零，不影响主报告。
        try {
            Long viewCount = behaviorMapper.selectCount(new LambdaQueryWrapper<EduUserBehavior>()
                    .eq(EduUserBehavior::getUserId, userId)
                    .eq(EduUserBehavior::getBehaviorType, "VIEW")
                    .eq(EduUserBehavior::getTargetType, "NOTE"));
            report.setViewCount(viewCount == null ? 0 : viewCount.intValue());
        } catch (Exception e) {
            report.setViewCount(0);
        }

        // 掌握三态统计：基于收藏的 mastered_status，未收藏/未标记的笔记计入「未学习」。
        // 批量查该用户对自己笔记的收藏记录，避免逐篇查询（N+1）；缺列时降级为全部未学习。
        int mastered = 0, unmastered = 0, unstudied = 0;
        List<Long> ownNoteIds = notes.stream().map(EduNote::getId).filter(Objects::nonNull).collect(Collectors.toList());
        Map<Long, String> masteredByNote = new HashMap<>();
        if (!ownNoteIds.isEmpty()) {
            try {
                for (EduNoteFavorite fav : favoriteMapper.selectList(new LambdaQueryWrapper<EduNoteFavorite>()
                        .eq(EduNoteFavorite::getUserId, userId)
                        .in(EduNoteFavorite::getNoteId, ownNoteIds))) {
                    if (fav.getMasteredStatus() != null) {
                        masteredByNote.put(fav.getNoteId(), fav.getMasteredStatus());
                    }
                }
            } catch (Exception e) {
                masteredByNote.clear();
            }
        }
        for (Long nid : ownNoteIds) {
            String s = masteredByNote.get(nid);
            if ("MASTERED".equals(s)) mastered++;
            else if ("UNMASTERED".equals(s)) unmastered++;
            else unstudied++;
        }
        report.setMasteredCount(mastered);
        report.setUnmasteredCount(unmastered);
        report.setUnstudiedCount(unstudied);

        List<Long> noteIds = ownNoteIds;
        // 复用已查询的最新有效评价，避免重复访问数据库；查询失败不影响主报告
        List<AiNoteEvaluation> evaluations = Collections.emptyList();
        try {
            evaluations = latestEvaluations(noteIds);
        } catch (Exception ignored) {
            // 统计增强项失败静默
        }
        Map<String, Integer> coverageSum = new LinkedHashMap<>();
        Map<String, Integer> coverageCount = new LinkedHashMap<>();
        List<String> suggestions = new ArrayList<>();

        for (AiNoteEvaluation evaluation : evaluations) {
            JsonNode root = readTree(evaluation.getResultJson());
            if (root == null) continue;
            accumulateKnowledge(root, coverageSum, coverageCount);
            collectSuggestions(root, suggestions);
        }

        Map<String, Integer> coverage = new LinkedHashMap<>();
        List<String> weakPoints = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : coverageSum.entrySet()) {
            int avg = entry.getValue() / coverageCount.get(entry.getKey());
            coverage.put(entry.getKey(), avg);
            if (avg < 60) {
                weakPoints.add(entry.getKey());
            }
        }
        report.setKnowledgeCoverage(coverage);
        report.setWeakPoints(weakPoints);
        report.setTrend(List.of("累计笔记 " + notes.size() + " 篇，已分析 "
                + (coverage.isEmpty() ? 0 : evaluationsCount(noteIds)) + " 篇"));
        report.setSuggestions(suggestions.stream().distinct().limit(5).collect(Collectors.toList()));

        // 新增统计维度：三评分均值、有效分析篇数、近8周行为/笔记趋势（失败静默，不影响主报告）
        try {
            fillScoreAverages(evaluations, report::setAvgCompleteness, report::setAvgAccuracy, report::setAvgLogic);
        } catch (Exception ignored) {
        }
        report.setAnalyzedCount(evaluations.size());
        try {
            report.setBehaviorTrend(buildBehaviorTrend(userId));
        } catch (Exception ignored) {
            report.setBehaviorTrend(Collections.emptyList());
        }
        try {
            report.setNoteTrend(buildNoteTrend(notes));
        } catch (Exception ignored) {
            report.setNoteTrend(Collections.emptyList());
        }
        return report;
    }

    @Override
    public CourseInsight getCourseInsight(Long userId, Long offeringId) {
        // 成员校验：仅该课程的活跃成员可查看群体分析，防止枚举 offeringId 拉取任意课程数据
        Long selfMember = memberMapper.selectCount(new LambdaQueryWrapper<EduCourseMember>()
                .eq(EduCourseMember::getOfferingId, offeringId)
                .eq(EduCourseMember::getUserId, userId)
                .eq(EduCourseMember::getStatus, 1));
        if (userId == null || selfMember == null || selfMember == 0) {
            throw new BizException(ErrorCode.NOT_COURSE_MEMBER);
        }

        // 样本公平：群体分析只纳入「已审核通过的共享笔记」，排除私人笔记/草稿/待审核，
        // 避免把个体私有内容当群体样本，也避免泄露未公开内容。
        List<EduNote> notes = noteMapper.selectList(new LambdaQueryWrapper<EduNote>()
                .eq(EduNote::getOfferingId, offeringId)
                .eq(EduNote::getVisibility, "SHARED")
                .eq(EduNote::getAuditStatus, "APPROVED")
                .eq(EduNote::getDeleted, 0));
        List<Long> noteIds = notes.stream().map(EduNote::getId).collect(Collectors.toList());
        Map<Long, Long> noteOwner = notes.stream()
                .filter(n -> n.getUserId() != null)
                .collect(Collectors.toMap(EduNote::getId, EduNote::getUserId, (a, b) -> a));

        // 样本量按"实际贡献了成功分析的去重用户数"计算，而非课程成员总数：
        // 避免 100 人课程仅 1 人提交时把该个体结果当群体细分下发。
        // 只取每篇笔记当前最新版本的有效评价，避免旧版本重复参与统计。
        List<AiNoteEvaluation> allEvaluations = latestEvaluations(noteIds);
        Set<Long> contributors = new LinkedHashSet<>();
        for (AiNoteEvaluation evaluation : allEvaluations) {
            Long owner = noteOwner.get(evaluation.getNoteId());
            if (owner != null) {
                contributors.add(owner);
            }
        }
        int participants = contributors.size();

        // 教学反馈人数：对本课程已审核共享笔记做过掌握标记（MASTERED/UNMASTERED）的去重学生数。
        // 用真实掌握标记作为反馈信号，避免 feedback_count 恒 0。
        int feedbackCount = 0;
        if (!noteIds.isEmpty()) {
            try {
                List<EduNoteFavorite> marks = favoriteMapper.selectList(new LambdaQueryWrapper<EduNoteFavorite>()
                        .in(EduNoteFavorite::getNoteId, noteIds)
                        .in(EduNoteFavorite::getMasteredStatus, "MASTERED", "UNMASTERED"));
                feedbackCount = (int) marks.stream()
                        .map(EduNoteFavorite::getUserId)
                        .filter(Objects::nonNull)
                        .distinct()
                        .count();
            } catch (Exception ignored) {
                // mastered_status 列缺失时降级为 0，不影响课程分析主流程
            }
        }

        CourseInsight insight = new CourseInsight();
        insight.setOfferingId(offeringId);
        insight.setParticipantCount(participants);
        insight.setNoteCount(noteIds.size());
        insight.setFeedbackCount(feedbackCount);

        // 新增统计维度：即使样本不足也先填充（样本笔记/评价已查到，可算）
        try {
            fillScoreAverages(allEvaluations, insight::setAvgCompleteness, insight::setAvgAccuracy, insight::setAvgLogic);
        } catch (Exception ignored) {
        }
        insight.setAnalyzedCount(allEvaluations.size());
        try {
            insight.setBehaviorTrend(buildCourseBehaviorTrend(noteIds));
        } catch (Exception ignored) {
            insight.setBehaviorTrend(Collections.emptyList());
        }

        // 人数不足阈值：不展示细分数据，仅返回样本量说明
        if (participants < minParticipants) {
            insight.setInsufficientSample(true);
            insight.setKnowledgeDistribution(Collections.emptyMap());
            insight.setWeakPoints(Collections.emptyList());
            insight.setSuggestions(List.of("参与人数不足 " + minParticipants + " 人，暂不生成群体细分分析。"));
            saveInsight(insight);
            return insight;
        }

        insight.setInsufficientSample(false);
        Map<String, Integer> coverageSum = new LinkedHashMap<>();
        Map<String, Integer> coverageCount = new LinkedHashMap<>();
        List<String> suggestions = new ArrayList<>();
        // 复用上面已查询的 allEvaluations，避免重复访问数据库
        for (AiNoteEvaluation evaluation : allEvaluations) {
            JsonNode root = readTree(evaluation.getResultJson());
            if (root == null) continue;
            accumulateKnowledge(root, coverageSum, coverageCount);
            collectSuggestions(root, suggestions);
        }
        Map<String, Integer> distribution = new LinkedHashMap<>();
        List<String> weakPoints = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : coverageSum.entrySet()) {
            int avg = entry.getValue() / coverageCount.get(entry.getKey());
            distribution.put(entry.getKey(), avg);
            if (avg < 60) {
                weakPoints.add(entry.getKey());
            }
        }
        insight.setKnowledgeDistribution(distribution);
        insight.setWeakPoints(weakPoints);
        insight.setSuggestions(suggestions.stream().distinct().limit(5).collect(Collectors.toList()));
        saveInsight(insight);
        return insight;
    }

    /** 记录 AI 分析行为（失败静默，不影响主流程）。 */
    private void recordAnalyzeBehavior(Long userId, Long noteId) {
        try {
            EduUserBehavior b = new EduUserBehavior();
            b.setUserId(userId);
            b.setBehaviorType("AI_ANALYZE");
            b.setTargetType("NOTE");
            b.setTargetId(noteId);
            b.setCreatedAt(LocalDateTime.now());
            behaviorMapper.insert(b);
        } catch (Exception ignored) {
            // 行为记录失败不影响主流程
        }
    }

    /** 校验笔记可读：私有仅拥有者，他人须 SHARED 且 APPROVED */
    private EduNote requireReadableNote(Long userId, Long noteId) {
        EduNote note = noteMapper.selectById(noteId);
        if (note == null || (note.getDeleted() != null && note.getDeleted() == 1)) {
            throw new BizException(ErrorCode.NOTE_NOT_FOUND);
        }
        boolean owner = note.getUserId() != null && note.getUserId().equals(userId);
        boolean sharedApproved = "SHARED".equals(note.getVisibility())
                && "APPROVED".equals(note.getAuditStatus());
        if (!owner && !sharedApproved) {
            throw new BizException(ErrorCode.NOTE_NO_PERMISSION);
        }
        return note;
    }

    /** 判断任务是否卡死：以最后运行时间为准，无最后运行时间则以创建时间为准 */
    private boolean isStuck(AiAnalysisTask task, LocalDateTime stuckBefore) {
        LocalDateTime reference = task.getLastRunAt() != null ? task.getLastRunAt() : task.getCreatedAt();
        return reference != null && reference.isBefore(stuckBefore);
    }

    private AnalyzeResponse toAnalyzeResponse(AiAnalysisTask task) {
        AnalyzeResponse response = new AnalyzeResponse();
        response.setTaskId(task.getId());
        response.setStatus(task.getStatus());
        return response;
    }

    private JsonNode readTree(String json) {
        if (json == null) return null;
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            return null;
        }
    }

    private void accumulateKnowledge(JsonNode root, Map<String, Integer> sum, Map<String, Integer> count) {
        JsonNode points = root.get("knowledgePoints");
        if (points == null || !points.isArray()) return;
        for (JsonNode point : points) {
            String name = point.path("name").asText(null);
            if (name == null) continue;
            int coverage = point.path("coverage").asInt(0);
            sum.merge(name, coverage, Integer::sum);
            count.merge(name, 1, Integer::sum);
        }
    }

    private void collectSuggestions(JsonNode root, List<String> suggestions) {
        JsonNode nodes = root.get("suggestions");
        if (nodes == null || !nodes.isArray()) return;
        for (JsonNode node : nodes) {
            String text = node.asText(null);
            if (text != null && !text.isBlank()) {
                suggestions.add(text);
            }
        }
    }

    private int evaluationsCount(List<Long> noteIds) {
        if (noteIds == null || noteIds.isEmpty()) return 0;
        Long count = evaluationMapper.selectCount(new LambdaQueryWrapper<AiNoteEvaluation>()
                .in(AiNoteEvaluation::getNoteId, noteIds)
                .eq(AiNoteEvaluation::getStatus, "SUCCESS"));
        return count == null ? 0 : count.intValue();
    }

    private void saveInsight(CourseInsight insight) {
        try {
            AiCourseInsight entity = new AiCourseInsight();
            entity.setOfferingId(insight.getOfferingId());
            entity.setParticipantCount(insight.getParticipantCount());
            entity.setNoteCount(insight.getNoteCount());
            // 样本口径：记录有效样本数、数据来源、教学反馈人数
            entity.setEffectiveSampleCount(insight.getParticipantCount());
            entity.setFeedbackCount(insight.getFeedbackCount());
            entity.setDataSource("MIXED");
            entity.setResultJson(objectMapper.writeValueAsString(insight));
            entity.setGeneratedAt(LocalDateTime.now());
            insightMapper.insert(entity);
        } catch (Exception ignored) {
            // 报告落库失败不影响本次返回
        }
    }

    /**
     * 取每篇笔记当前最新版本的有效 AI 评价（避免同一笔记 V1/V2 多次分析重复参与统计）。
     * 先按 noteId 查全部 SUCCESS 评价，再按 noteId 分组取 noteVersion 最大的一条。
     */
    private List<AiNoteEvaluation> latestEvaluations(List<Long> noteIds) {
        if (noteIds == null || noteIds.isEmpty()) return List.of();
        List<AiNoteEvaluation> all = evaluationMapper.selectList(new LambdaQueryWrapper<AiNoteEvaluation>()
                .in(AiNoteEvaluation::getNoteId, noteIds)
                .eq(AiNoteEvaluation::getStatus, "SUCCESS"));
        Map<Long, AiNoteEvaluation> latest = new HashMap<>();
        for (AiNoteEvaluation e : all) {
            AiNoteEvaluation cur = latest.get(e.getNoteId());
            int ev = e.getNoteVersion() == null ? 0 : e.getNoteVersion();
            int cv = cur == null || cur.getNoteVersion() == null ? -1 : cur.getNoteVersion();
            if (ev >= cv) latest.put(e.getNoteId(), e);
        }
        return new ArrayList<>(latest.values());
    }

    /** 近8周行为/笔记趋势的周标签格式（周一为周起点，label="MM-dd"） */
    private static final DateTimeFormatter WEEK_LABEL_FMT = DateTimeFormatter.ofPattern("MM-dd");

    /** 保留 1 位小数：Math.round(avg*10)/10.0 */
    private double round1(double avg) {
        return Math.round(avg * 10) / 10.0;
    }

    /**
     * 计算三维度评分均值并写回 DTO。BigDecimal 为 null 则跳过该维度；
     * 某维度无有效分数时对应 setter 传 null（前端不显示）。
     */
    private void fillScoreAverages(List<AiNoteEvaluation> evaluations,
                                   Consumer<Double> completenessSetter,
                                   Consumer<Double> accuracySetter,
                                   Consumer<Double> logicSetter) {
        double cSum = 0, aSum = 0, lSum = 0;
        int cCount = 0, aCount = 0, lCount = 0;
        if (evaluations != null) {
            for (AiNoteEvaluation e : evaluations) {
                if (e == null) continue;
                if (e.getCompletenessScore() != null) {
                    cSum += e.getCompletenessScore().doubleValue();
                    cCount++;
                }
                if (e.getAccuracyScore() != null) {
                    aSum += e.getAccuracyScore().doubleValue();
                    aCount++;
                }
                if (e.getLogicScore() != null) {
                    lSum += e.getLogicScore().doubleValue();
                    lCount++;
                }
            }
        }
        Double cAvg = cCount == 0 ? null : round1(cSum / cCount);
        Double aAvg = aCount == 0 ? null : round1(aSum / aCount);
        Double lAvg = lCount == 0 ? null : round1(lSum / lCount);
        completenessSetter.accept(cAvg);
        accuracySetter.accept(aAvg);
        logicSetter.accept(lAvg);
    }

    /** 取某个时间点所在自然周的周一 */
    private LocalDate weekStart(LocalDateTime time) {
        return time.toLocalDate().with(DayOfWeek.MONDAY);
    }

    /** 生成近 8 周的周一日期（含本周，升序，共 8 个点） */
    private List<LocalDate> lastEightWeekStarts() {
        LocalDate thisMonday = LocalDate.now().with(DayOfWeek.MONDAY);
        List<LocalDate> weeks = new ArrayList<>();
        for (int i = 7; i >= 0; i--) {
            weeks.add(thisMonday.minusWeeks(i));
        }
        return weeks;
    }

    /** 把「周一日期 -> 计数」映射转成近 8 周 StatPoint 列表（不足补 0） */
    private List<StatPoint> toWeekTrend(Map<LocalDate, Integer> countByWeek) {
        List<StatPoint> points = new ArrayList<>();
        for (LocalDate monday : lastEightWeekStarts()) {
            points.add(new StatPoint(monday.format(WEEK_LABEL_FMT), countByWeek.getOrDefault(monday, 0)));
        }
        return points;
    }

    /** 近 8 周该用户的全部学习行为数（按自然周聚合，失败静默返回全 0） */
    private List<StatPoint> buildBehaviorTrend(Long userId) {
        Map<LocalDate, Integer> byWeek = new HashMap<>();
        try {
            LocalDateTime since = LocalDateTime.now().minusDays(56);
            List<EduUserBehavior> behaviors = behaviorMapper.selectList(new LambdaQueryWrapper<EduUserBehavior>()
                    .eq(EduUserBehavior::getUserId, userId)
                    .ge(EduUserBehavior::getCreatedAt, since)
                    .orderByAsc(EduUserBehavior::getCreatedAt));
            if (behaviors != null) {
                for (EduUserBehavior b : behaviors) {
                    if (b == null || b.getCreatedAt() == null) continue;
                    byWeek.merge(weekStart(b.getCreatedAt()), 1, Integer::sum);
                }
            }
        } catch (Exception ignored) {
            // 统计失败不影响主报告
        }
        return toWeekTrend(byWeek);
    }

    /** 近 8 周笔记产出数（按笔记 createdAt 自然周聚合） */
    private List<StatPoint> buildNoteTrend(List<EduNote> notes) {
        Map<LocalDate, Integer> byWeek = new HashMap<>();
        if (notes == null) return toWeekTrend(byWeek);
        try {
            for (EduNote n : notes) {
                if (n == null || n.getCreatedAt() == null) continue;
                byWeek.merge(weekStart(n.getCreatedAt()), 1, Integer::sum);
            }
        } catch (Exception ignored) {
            // 统计失败不影响主报告
        }
        return toWeekTrend(byWeek);
    }

    /** 近 8 周该课程笔记上的行为数（匿名聚合；noteIds 为空返回空列表） */
    private List<StatPoint> buildCourseBehaviorTrend(List<Long> noteIds) {
        if (noteIds == null || noteIds.isEmpty()) return Collections.emptyList();
        Map<LocalDate, Integer> byWeek = new HashMap<>();
        try {
            LocalDateTime since = LocalDateTime.now().minusDays(56);
            List<EduUserBehavior> behaviors = behaviorMapper.selectList(new LambdaQueryWrapper<EduUserBehavior>()
                    .eq(EduUserBehavior::getTargetType, "NOTE")
                    .in(EduUserBehavior::getTargetId, noteIds)
                    .ge(EduUserBehavior::getCreatedAt, since)
                    .orderByAsc(EduUserBehavior::getCreatedAt));
            if (behaviors != null) {
                for (EduUserBehavior b : behaviors) {
                    if (b == null || b.getCreatedAt() == null) continue;
                    byWeek.merge(weekStart(b.getCreatedAt()), 1, Integer::sum);
                }
            }
        } catch (Exception ignored) {
            // 统计失败不影响主报告
        }
        return toWeekTrend(byWeek);
    }

    // ---------------- 按需生成 AI 学习诊断 ----------------

    @Override
    public AiDiagnosisResponse generateDiagnosis(Long userId, AiDiagnosisRequest request) {
        if (request == null || request.getReportType() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "报告类型不能为空");
        }
        String type = request.getReportType();
        String contextText;
        String fingerprint;
        if ("PERSONAL".equals(type)) {
            PersonalReport report = getPersonalReport(userId);
            contextText = buildPersonalContext(report);
            fingerprint = report.getAnalyzedCount() + "_"
                    + report.getAvgCompleteness() + "_"
                    + (report.getWeakPoints() == null ? 0 : report.getWeakPoints().hashCode());
        } else if ("COURSE".equals(type)) {
            Long courseId = request.getCourseId();
            if (courseId == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "课程ID不能为空");
            }
            CourseInsight insight = getCourseInsight(userId, courseId); // 非成员自动抛 NOT_COURSE_MEMBER
            contextText = buildCourseContext(insight);
            fingerprint = insight.getAnalyzedCount() + "_"
                    + insight.getAvgCompleteness() + "_"
                    + (insight.getWeakPoints() == null ? 0 : insight.getWeakPoints().hashCode());
        } else {
            throw new BizException(ErrorCode.BAD_REQUEST, "不支持的报告类型：" + type);
        }

        // 内容指纹：场景 + 报告类型 + courseId + 统计指纹 + 问题模板（同一内容命中即复用，不重复烧 token）
        String key = contentCache.fingerprint("REPORT_DIAGNOSIS", type,
                String.valueOf(request.getCourseId()), fingerprint);
        String cachedJson = contentCache.get(key);
        if (cachedJson != null) {
            try {
                AiDiagnosisResponse cached = objectMapper.readValue(cachedJson, AiDiagnosisResponse.class);
                cached.setCached(true);
                return cached;
            } catch (Exception ignored) {
                // 缓存内容解析失败则忽略缓存，重新生成
            }
        }

        String question = "请基于以上学习统计数据，用中文写一段2-4句的学习诊断，"
                + "并针对薄弱知识点给出2-4条具体学习建议。"
                + "只输出两段：第一段诊断，第二段建议（建议用换行分条）。不要编造数据中没有的信息。";

        String raw;
        try {
            raw = aiProvider.chat(contextText, java.util.Collections.emptyList(), question);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "AI 诊断生成失败，请稍后重试");
        }

        String[] parts = parseDiagnosis(raw);
        AiDiagnosisResponse response = new AiDiagnosisResponse();
        response.setDiagnosis(parts[0]);
        response.setAdvice(parts[1]);
        response.setModelName(aiProvider.modelName());
        response.setCached(false);
        try {
            contentCache.put("REPORT_DIAGNOSIS", key,
                    objectMapper.writeValueAsString(response), aiProvider.modelName(), null);
        } catch (Exception ignored) {
            // 缓存写入失败不影响本次返回
        }
        // V9 留痕：诊断生成成功后记录用户维度 AI 内容（失败静默，不影响主流程）
        try {
            recordService.record(userId, "REPORT_DIAGNOSIS", type,
                    clip(response.getDiagnosis(), 80), aiProvider.modelName());
        } catch (Exception ignored) {
            // 记录失败不影响诊断主流程
        }
        return response;
    }

    // ---------------- 课程笔记 AI 一键总结 ----------------

    @Override
    public CourseNoteSummaryResponse summarizeCourseNotes(Long userId, Long offeringId) {
        if (offeringId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "课程ID不能为空");
        }
        // 成员校验：仅该课程的活跃成员可总结，防止枚举 offeringId 拉取任意课程笔记
        Long selfMember = memberMapper.selectCount(new LambdaQueryWrapper<EduCourseMember>()
                .eq(EduCourseMember::getOfferingId, offeringId)
                .eq(EduCourseMember::getUserId, userId)
                .eq(EduCourseMember::getStatus, 1));
        if (userId == null || selfMember == null || selfMember == 0) {
            throw new BizException(ErrorCode.NOT_COURSE_MEMBER);
        }

        // 只取已审核公开的笔记，按创建时间倒序取前 30 篇，避免 context 过长
        List<EduNote> notes = noteMapper.selectList(new LambdaQueryWrapper<EduNote>()
                .eq(EduNote::getOfferingId, offeringId)
                .eq(EduNote::getVisibility, "SHARED")
                .eq(EduNote::getAuditStatus, "APPROVED")
                .eq(EduNote::getDeleted, 0)
                .orderByDesc(EduNote::getCreatedAt)
                .last("LIMIT 30"));
        int noteCount = notes == null ? 0 : notes.size();
        if (noteCount == 0) {
            CourseNoteSummaryResponse empty = new CourseNoteSummaryResponse();
            empty.setSummary("该课程暂无已审核公开的笔记可供总结");
            empty.setNoteCount(0);
            empty.setCached(false);
            empty.setModelName(aiProvider.modelName());
            return empty;
        }

        // 内容指纹：篇数 + 每篇 id:currentVersion（内容变则版本变），命中即复用不重复烧 token
        StringBuilder notesFp = new StringBuilder().append(noteCount);
        for (EduNote n : notes) {
            notesFp.append("|").append(n.getId()).append(":").append(n.getCurrentVersion());
        }
        String key = contentCache.fingerprint("COURSE_NOTE_SUMMARY",
                String.valueOf(offeringId), notesFp.toString());
        String cachedJson = contentCache.get(key);
        if (cachedJson != null) {
            try {
                CourseNoteSummaryResponse cached = objectMapper.readValue(cachedJson, CourseNoteSummaryResponse.class);
                cached.setCached(true);
                return cached;
            } catch (Exception ignored) {
                // 缓存内容解析失败则忽略缓存，重新生成
            }
        }

        // 拼 contextText：每篇笔记 title + content 前 500 字并标序号；只用已审核公开笔记正文，安全
        StringBuilder contextText = new StringBuilder();
        int idx = 1;
        for (EduNote n : notes) {
            contextText.append("笔记").append(idx++).append("：")
                    .append(n.getTitle() == null ? "" : n.getTitle()).append("\n");
            String c = n.getContent() == null ? "" : n.getContent();
            contextText.append(c.length() > 500 ? c.substring(0, 500) : c).append("\n\n");
        }
        String question = "请基于以上课程笔记内容，用中文写一段300字以内的课程学习总结，"
                + "概括核心知识点与主题。不要编造笔记中没有的内容。";

        String raw;
        try {
            raw = aiProvider.chat(contextText.toString(), java.util.Collections.emptyList(), question);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "课程笔记总结生成失败，请稍后重试");
        }

        CourseNoteSummaryResponse response = new CourseNoteSummaryResponse();
        response.setSummary(raw);
        response.setNoteCount(noteCount);
        response.setModelName(aiProvider.modelName());
        response.setCached(false);
        try {
            contentCache.put("COURSE_NOTE_SUMMARY", key,
                    objectMapper.writeValueAsString(response), aiProvider.modelName(), null);
        } catch (Exception ignored) {
            // 缓存写入失败不影响本次返回
        }
        // V9 留痕：课程笔记总结成功后记录用户维度 AI 内容（失败静默，不影响主流程）
        // 该类未注入课程 Mapper，标题按约定使用兜底值"课程笔记总结"
        try {
            recordService.record(userId, "COURSE_NOTE_SUMMARY", "课程笔记总结",
                    clip(response.getSummary(), 80), aiProvider.modelName());
        } catch (Exception ignored) {
            // 记录失败不影响总结主流程
        }
        return response;
    }

    /** 个人报告 -> AI 上下文文本（只用统计数字/DTO 字段，不注入笔记正文） */
    private String buildPersonalContext(PersonalReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("报告类型：个人学习报告。\n");
        sb.append("笔记总数：").append(nvl(report.getTotalNotes())).append(" 篇；");
        sb.append("已分析：").append(nvl(report.getAnalyzedCount())).append(" 篇；");
        sb.append("笔记浏览次数：").append(nvl(report.getViewCount())).append("。\n");
        sb.append("掌握三态：已掌握 ").append(nvl(report.getMasteredCount()))
                .append(" 篇，未掌握 ").append(nvl(report.getUnmasteredCount()))
                .append(" 篇，未学习 ").append(nvl(report.getUnstudiedCount())).append(" 篇。\n");
        sb.append("三评分均值：完整度 ").append(score(report.getAvgCompleteness()))
                .append("，准确度 ").append(score(report.getAvgAccuracy()))
                .append("，逻辑性 ").append(score(report.getAvgLogic())).append("。\n");
        appendKnowledge(sb, "知识点覆盖率", report.getKnowledgeCoverage());
        appendList(sb, "薄弱知识点", report.getWeakPoints());
        appendTrend(sb, "行为趋势点数", report.getBehaviorTrend());
        appendTrend(sb, "笔记趋势点数", report.getNoteTrend());
        return sb.toString();
    }

    /** 课程报告 -> AI 上下文文本（只用统计数字/DTO 字段，不注入笔记正文） */
    private String buildCourseContext(CourseInsight insight) {
        StringBuilder sb = new StringBuilder();
        sb.append("报告类型：课程群体学习报告。\n");
        sb.append("参与人数：").append(nvl(insight.getParticipantCount())).append("；");
        sb.append("笔记总数：").append(nvl(insight.getNoteCount())).append(" 篇；");
        sb.append("已分析：").append(nvl(insight.getAnalyzedCount())).append(" 篇；");
        sb.append("反馈人数：").append(nvl(insight.getFeedbackCount())).append("。\n");
        sb.append("样本状态：").append(insight.isInsufficientSample() ? "样本不足，未生成细分数据" : "样本充足").append("。\n");
        sb.append("三评分均值：完整度 ").append(score(insight.getAvgCompleteness()))
                .append("，准确度 ").append(score(insight.getAvgAccuracy()))
                .append("，逻辑性 ").append(score(insight.getAvgLogic())).append("。\n");
        appendKnowledge(sb, "知识点覆盖率", insight.getKnowledgeDistribution());
        appendList(sb, "薄弱知识点", insight.getWeakPoints());
        appendTrend(sb, "行为趋势点数", insight.getBehaviorTrend());
        return sb.toString();
    }

    private void appendKnowledge(StringBuilder sb, String label, Map<String, Integer> coverage) {
        sb.append(label).append("：");
        if (coverage == null || coverage.isEmpty()) {
            sb.append("无");
        } else {
            int i = 0;
            for (Map.Entry<String, Integer> e : coverage.entrySet()) {
                if (i++ > 0) sb.append("；");
                sb.append(e.getKey()).append("=").append(e.getValue());
                if (i >= 10) { sb.append("…（仅列前10项）"); break; }
            }
        }
        sb.append("。\n");
    }

    private void appendList(StringBuilder sb, String label, List<String> items) {
        sb.append(label).append("：");
        if (items == null || items.isEmpty()) {
            sb.append("无");
        } else {
            sb.append(String.join("、", items));
        }
        sb.append("。\n");
    }

    private void appendTrend(StringBuilder sb, String label, List<StatPoint> trend) {
        sb.append(label).append("：").append(trend == null ? 0 : trend.size()).append("。\n");
    }

    private String nvl(Integer v) { return v == null ? "0" : String.valueOf(v); }
    private String score(Double v) { return v == null ? "无" : String.valueOf(v); }

    /** 按第一个换行或“建议”关键字切成 [诊断, 建议]；解析不出则诊断放全文、建议给通用兜底 */
    private String[] parseDiagnosis(String raw) {
        String text = raw == null ? "" : raw.trim();
        String diagnosis = text;
        String advice = "建议持续积累笔记、关注薄弱知识点的复习。";
        int split = -1;
        int nl = text.indexOf('\n');
        if (nl > 0) {
            split = nl;
        } else {
            int kw = text.indexOf("建议");
            if (kw > 0) split = kw;
        }
        if (split > 0) {
            String d = text.substring(0, split).trim();
            String a = text.substring(split).trim();
            if (!d.isEmpty() && !a.isEmpty()) {
                diagnosis = d;
                advice = a;
            }
        }
        return new String[]{diagnosis, advice};
    }

    /** 摘要截取，null 原样返回 */
    private static String clip(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() > max ? text.substring(0, max) : text;
    }

}
