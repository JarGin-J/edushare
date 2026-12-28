package com.edushare.statistics.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.ai.dto.CourseInsight;
import com.edushare.ai.dto.PersonalReport;
import com.edushare.ai.service.AiAnalysisService;
import com.edushare.knowledge.entity.EduFavoriteItem;
import com.edushare.knowledge.entity.EduKnowledgeFavorite;
import com.edushare.knowledge.mapper.EduFavoriteItemMapper;
import com.edushare.knowledge.mapper.EduKnowledgeFavoriteMapper;
import com.edushare.course.entity.EduCourseMember;
import com.edushare.course.mapper.EduCourseMemberMapper;
import com.edushare.note.entity.CampusPost;
import com.edushare.note.entity.EduNote;
import com.edushare.note.entity.EduNoteLike;
import com.edushare.note.mapper.CampusPostMapper;
import com.edushare.note.mapper.EduNoteLikeMapper;
import com.edushare.note.mapper.EduNoteFavoriteMapper;
import com.edushare.note.mapper.EduNoteMapper;
import com.edushare.statistics.dto.GroupStats;
import com.edushare.statistics.dto.PersonalStats;
import com.edushare.statistics.service.StatisticsService;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 统计聚合实现（FR-037~FR-047 的数据聚合部分）。
 * 复用 AiAnalysisService 已实现并通过验证的聚合逻辑，避免重复计算口径。
 * 群体报告沿用 AI 模块的最低人数阈值与样本量脱敏规则。
 */
@Service
public class StatisticsServiceImpl implements StatisticsService {

    private final AiAnalysisService aiService;
    private final EduNoteMapper noteMapper;
    private final EduNoteFavoriteMapper favoriteMapper;
    private final EduCourseMemberMapper courseMemberMapper;
    private final CampusPostMapper campusPostMapper;
    private final EduKnowledgeFavoriteMapper favoriteFolderMapper;
    private final EduFavoriteItemMapper favoriteItemMapper;
    private final EduNoteLikeMapper likeMapper;

    public StatisticsServiceImpl(AiAnalysisService aiService,
                                  EduNoteMapper noteMapper,
                                  EduNoteFavoriteMapper favoriteMapper,
                                  EduCourseMemberMapper courseMemberMapper,
                                  CampusPostMapper campusPostMapper,
                                  EduKnowledgeFavoriteMapper favoriteFolderMapper,
                                  EduFavoriteItemMapper favoriteItemMapper,
                                  EduNoteLikeMapper likeMapper) {
        this.aiService = aiService;
        this.noteMapper = noteMapper;
        this.favoriteMapper = favoriteMapper;
        this.courseMemberMapper = courseMemberMapper;
        this.campusPostMapper = campusPostMapper;
        this.favoriteFolderMapper = favoriteFolderMapper;
        this.favoriteItemMapper = favoriteItemMapper;
        this.likeMapper = likeMapper;
    }

    @Override
    public PersonalStats personalStats(Long userId) {
        PersonalStats stats = new PersonalStats();
        // AI 报告属于统计增强项，任何异常都不能拖垮「笔记/收藏/课程」真实计数。
        try {
            PersonalReport report = aiService.getPersonalReport(userId);
            stats.setKnowledgeCoverage(report.getKnowledgeCoverage());
            stats.setWeakPoints(report.getWeakPoints());
            stats.setTrend(report.getTrend());
            stats.setSuggestions(report.getSuggestions());
            stats.setDisclaimer(report.getDisclaimer());
        } catch (Exception e) {
            stats.setKnowledgeCoverage(new LinkedHashMap<>());
            stats.setWeakPoints(new java.util.ArrayList<>());
            stats.setTrend(new java.util.ArrayList<>());
            stats.setSuggestions(new java.util.ArrayList<>());
        }

        // 真实计数字段：失败时归零，不影响主报告（FR-037 前端本地计算不准，改由后端直查真实计数）
        // 选择：与 getPersonalReport 口径一致，使用 .eq(EduNote::getUserId, userId) 单一条件；
        // edu_note 实体未加 @TableLogic，但应用 application.yml 配置了全局 logic-delete(deleted=1)，
        // 运行时 selectCount/selectList 会自动过滤已删除记录，故不再重复拼 .eq(deleted,0)。
        try {
            Long noteCount = noteMapper.selectCount(new LambdaQueryWrapper<EduNote>()
                    .eq(EduNote::getUserId, userId));
            stats.setNoteCount(noteCount == null ? 0 : noteCount.intValue());
        } catch (Exception e) {
            stats.setNoteCount(0);
        }
        // noteCount 与 totalNotes 保持同一口径、同一数值
        stats.setTotalNotes(stats.getNoteCount());
        // 收藏数 = 本人创建的收藏夹数量（与「我的收藏夹」页面入口口径一致）。
        // 不把收藏夹内条目数累加进来，也不把默认收藏夹单独算作一条“已收藏”，避免无收藏内容却显示 1。
        try {
            Long folderCount = favoriteFolderMapper.selectCount(new LambdaQueryWrapper<EduKnowledgeFavorite>()
                    .eq(EduKnowledgeFavorite::getUserId, userId)
                    .and(w -> w.ne(EduKnowledgeFavorite::getIsDefault, 1).or().isNull(EduKnowledgeFavorite::getIsDefault)));
            stats.setFavoriteCount(folderCount == null ? 0 : folderCount.intValue());
        } catch (Exception e) {
            stats.setFavoriteCount(0);
        }
        try {
            // 课程数按 offering_id 去重：count 无法去重，改用 selectList + stream distinct().count()
            List<EduCourseMember> members = courseMemberMapper.selectList(new LambdaQueryWrapper<EduCourseMember>()
                    .eq(EduCourseMember::getUserId, userId)
                    .eq(EduCourseMember::getStatus, 1)
                    .select(EduCourseMember::getOfferingId));
            long courseCount = members == null ? 0L : members.stream()
                    .map(EduCourseMember::getOfferingId)
                    .distinct()
                    .count();
            stats.setCourseCount((int) courseCount);
        } catch (Exception e) {
            stats.setCourseCount(0);
        }
        // 校园圈发帖数：按 user_id 直查 campus_post，失败时归零，不影响主报告
        try {
            Long campusPostCount = campusPostMapper.selectCount(new LambdaQueryWrapper<CampusPost>()
                    .eq(CampusPost::getUserId, userId));
            stats.setCampusPostCount(campusPostCount == null ? 0 : campusPostCount.intValue());
        } catch (Exception e) {
            stats.setCampusPostCount(0);
        }
        // 点赞数：当前用户真实点赞过的笔记数（edu_note_like 按 user_id 计数）
        try {
            Long likeCount = likeMapper.selectCount(new LambdaQueryWrapper<EduNoteLike>()
                    .eq(EduNoteLike::getUserId, userId));
            stats.setLikeCount(likeCount == null ? 0 : likeCount.intValue());
        } catch (Exception e) {
            stats.setLikeCount(0);
        }
        return stats;
    }

    @Override
    public GroupStats groupStats(Long userId, Long offeringId) {
        // 传真实 userId，由 AI 层校验调用者是该课程成员（防止枚举 offeringId 越权拉取群体数据）
        CourseInsight insight = aiService.getCourseInsight(userId, offeringId);
        GroupStats stats = new GroupStats();
        stats.setParticipantCount(insight.getParticipantCount());
        stats.setNoteCount(insight.getNoteCount());

        // 人数不足时不下发细分数据，避免识别到个人（FR-046/FR-047）
        if (insight.isInsufficientSample()) {
            stats.setKnowledgeDistribution(new LinkedHashMap<>());
            stats.setWeakPoints(new LinkedHashMap<>());
            return stats;
        }

        stats.setKnowledgeDistribution(insight.getKnowledgeDistribution());
        // 薄弱知识点按覆盖率数值量化（Map：知识点 → 覆盖率）
        Map<String, Integer> weakPoints = new LinkedHashMap<>();
        Map<String, Integer> distribution = insight.getKnowledgeDistribution();
        List<String> weakNames = insight.getWeakPoints();
        if (distribution != null && weakNames != null) {
            for (String name : weakNames) {
                Integer coverage = distribution.get(name);
                weakPoints.put(name, coverage == null ? 0 : coverage);
            }
        }
        stats.setWeakPoints(weakPoints);
        return stats;
    }
}
