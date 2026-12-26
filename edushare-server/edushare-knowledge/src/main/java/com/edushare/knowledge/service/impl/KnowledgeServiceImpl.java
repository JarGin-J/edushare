package com.edushare.knowledge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.page.PageResult;
import com.edushare.course.entity.EduKnowledgePoint;
import com.edushare.course.entity.EduCourse;
import com.edushare.course.entity.EduCourseOffering;
import com.edushare.course.mapper.EduCourseMapper;
import com.edushare.course.mapper.EduCourseOfferingMapper;
import com.edushare.course.mapper.EduKnowledgePointMapper;
import com.edushare.knowledge.dto.KnowledgeQueryRequest;
import com.edushare.knowledge.entity.EduKnowledgeContent;
import com.edushare.knowledge.entity.EduKnowledgeContentVersion;
import com.edushare.knowledge.entity.EduKnowledgeRelation;
import com.edushare.knowledge.entity.EduNoteKnowledge;
import com.edushare.knowledge.mapper.EduKnowledgeContentMapper;
import com.edushare.knowledge.mapper.EduKnowledgeContentVersionMapper;
import com.edushare.knowledge.mapper.EduKnowledgeRelationMapper;
import com.edushare.knowledge.mapper.EduNoteKnowledgeMapper;
import com.edushare.knowledge.service.KnowledgeService;
import com.edushare.note.entity.EduNote;
import com.edushare.note.entity.SysAuditRecord;
import com.edushare.note.mapper.EduNoteMapper;
import com.edushare.note.mapper.SysAuditRecordMapper;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 长期知识库业务实现（FR-048~FR-055）。
 * 入库内容默认长期保存，不因学期结束、课程归档、退课自动删除；仅通过 dispose 合规处置改变状态。
 */
@Service
public class KnowledgeServiceImpl implements KnowledgeService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_FROZEN = "FROZEN";
    private static final String STATUS_REMOVED = "REMOVED";

    private final EduKnowledgeContentMapper contentMapper;
    private final EduKnowledgeRelationMapper relationMapper;
    private final EduNoteKnowledgeMapper noteKnowledgeMapper;
    private final EduNoteMapper noteMapper;
    private final EduCourseOfferingMapper offeringMapper;
    private final EduCourseMapper courseMapper;
    private final SysAuditRecordMapper auditRecordMapper;
    private final SysUserMapper userMapper;
    private final EduKnowledgeContentVersionMapper contentVersionMapper;
    private final EduKnowledgePointMapper knowledgePointMapper;

    public KnowledgeServiceImpl(EduKnowledgeContentMapper contentMapper,
                                EduKnowledgeRelationMapper relationMapper,
                                EduNoteKnowledgeMapper noteKnowledgeMapper,
                                EduNoteMapper noteMapper,
                                EduCourseOfferingMapper offeringMapper,
                                EduCourseMapper courseMapper,
                                SysAuditRecordMapper auditRecordMapper,
                                SysUserMapper userMapper,
                                EduKnowledgeContentVersionMapper contentVersionMapper,
                                 EduKnowledgePointMapper knowledgePointMapper) {
        this.contentMapper = contentMapper;
        this.relationMapper = relationMapper;
        this.noteKnowledgeMapper = noteKnowledgeMapper;
        this.noteMapper = noteMapper;
        this.offeringMapper = offeringMapper;
        this.courseMapper = courseMapper;
        this.auditRecordMapper = auditRecordMapper;
        this.userMapper = userMapper;
        this.contentVersionMapper = contentVersionMapper;
        this.knowledgePointMapper = knowledgePointMapper;
    }

    @Override
    public PageResult<EduKnowledgeContent> search(KnowledgeQueryRequest request) {
        if (request == null) {
            request = new KnowledgeQueryRequest();
        }
        int page = request.getPage() == null || request.getPage() < 1 ? 1 : request.getPage();
        int size = request.getSize() == null || request.getSize() < 1 ? 20 : request.getSize();

        LambdaQueryWrapper<EduKnowledgeContent> q = new LambdaQueryWrapper<>();
        q.eq(EduKnowledgeContent::getStatus, STATUS_ACTIVE);
        q.eq(EduKnowledgeContent::getAuditStatus, "APPROVED");
        q.eq(request.getCourseId() != null, EduKnowledgeContent::getCourseId, request.getCourseId());
        q.eq(request.getChapterId() != null, EduKnowledgeContent::getChapterId, request.getChapterId());
        q.eq(request.getKnowledgePointId() != null,
                EduKnowledgeContent::getKnowledgePointId, request.getKnowledgePointId());
        q.eq(request.getFileType() != null && !request.getFileType().isBlank(),
                EduKnowledgeContent::getFileType, request.getFileType());
        if (request.getKeyword() != null && !request.getKeyword().isBlank()) {
            String kw = request.getKeyword().trim();
            q.and(w -> w.like(EduKnowledgeContent::getTitle, kw)
                    .or().like(EduKnowledgeContent::getContent, kw));
        }
        // 置顶优先：知识库全局置顶 → 课程内置顶 → 最新
        q.orderByDesc(EduKnowledgeContent::getPinGlobal);
        q.orderByDesc(EduKnowledgeContent::getPinCourse);
        q.orderByDesc(EduKnowledgeContent::getId);

        List<EduKnowledgeContent> all = contentMapper.selectList(q);
        fillCourseNames(all);

        // schoolId 在内容表中无直接列，通过开课实例反查归属学校后过滤
        if (request.getSchoolId() != null) {
            List<EduCourseOffering> offerings = offeringMapper.selectList(
                    new LambdaQueryWrapper<EduCourseOffering>()
                            .eq(EduCourseOffering::getSchoolId, request.getSchoolId()));
            Set<Long> offeringIds = offerings.stream().map(EduCourseOffering::getId)
                    .collect(Collectors.toSet());
            Set<Long> courseIds = offerings.stream().map(EduCourseOffering::getCourseId)
                    .collect(Collectors.toSet());
            all = all.stream().filter(c ->
                            (c.getOfferingId() != null && offeringIds.contains(c.getOfferingId()))
                                    || (c.getCourseId() != null && courseIds.contains(c.getCourseId())))
                    .collect(Collectors.toList());
        }

        long total = all.size();
        // 用 long 计算 offset 防止 (page-1)*size 整数溢出导致 subList 负下标
        long offsetLong = (long) (page - 1) * size;
        int from = offsetLong >= total ? (int) total : (int) offsetLong;
        int to = Math.min(from + size, all.size());
        return PageResult.of(all.subList(from, to), total, page, size);
    }

    @Override
    @Transactional
    public EduKnowledgeContent ingestFromNote(Long noteId) {
        EduNote note = noteMapper.selectById(noteId);
        if (note == null || (note.getDeleted() != null && note.getDeleted() == 1)) {
            throw new BizException(ErrorCode.NOTE_NOT_FOUND);
        }
        if (!"SHARED".equals(note.getVisibility()) || !"APPROVED".equals(note.getAuditStatus())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅已审核通过的共享笔记可入库");
        }

        // 幂等：按 sourceNoteId 已入库时，按笔记当前版本决定是否更新
        int noteVersion = note.getCurrentVersion() == null ? 1 : note.getCurrentVersion();
        EduKnowledgeContent exists = contentMapper.selectOne(
                new LambdaQueryWrapper<EduKnowledgeContent>()
                        .eq(EduKnowledgeContent::getSourceNoteId, noteId)
                        .last("LIMIT 1"));
        if (exists != null) {
            // 版本相同：真正幂等，直接返回
            if (exists.getVersion() != null && exists.getVersion() == noteVersion) {
                return exists;
            }
            // 笔记已改版：更新主表内容到最新版本
            exists.setTitle(note.getTitle());
            exists.setContent(note.getContent());
            exists.setVersion(noteVersion);
            exists.setUpdatedAt(LocalDateTime.now());
            contentMapper.updateById(exists);
            // 写入版本历史（唯一键 uk_kc_version：同一 contentId+version 只写一次）
            saveVersionIfAbsent(exists.getId(), noteVersion, note.getTitle(), note.getContent(),
                    noteVersion, LocalDateTime.now());
            return exists;
        }

        EduKnowledgeContent content = new EduKnowledgeContent();
        content.setTitle(note.getTitle());
        content.setContent(note.getContent());
        content.setSourceNoteId(note.getId());
        content.setContributorId(note.getUserId());
        content.setOfferingId(note.getOfferingId());
        content.setCourseId(resolveCourseId(note.getOfferingId()));
        content.setAuditStatus("APPROVED");
        content.setStatus(STATUS_ACTIVE);
        content.setVersion(1);

        EduNoteKnowledge nk = noteKnowledgeMapper.selectOne(
                new LambdaQueryWrapper<EduNoteKnowledge>()
                        .eq(EduNoteKnowledge::getNoteId, noteId)
                        .last("LIMIT 1"));
        if (nk != null) {
            content.setKnowledgePointId(nk.getKnowledgePointId());
        }
        contentMapper.insert(content);
        // 首次入库也写一条版本历史
        saveVersionIfAbsent(content.getId(), 1, note.getTitle(), note.getContent(),
                noteVersion, LocalDateTime.now());

        // 记录来源与入库动作（FR-055）
        SysAuditRecord record = new SysAuditRecord();
        record.setBizType("KNOWLEDGE_IN");
        record.setBizId(content.getId());
        record.setOperatorId(note.getUserId());
        record.setSource("SYSTEM");
        record.setAction("INGEST");
        record.setDetail("笔记 " + noteId + " 合规入库");
        auditRecordMapper.insert(record);
        return content;
    }

    @Override
    public EduKnowledgeContent getDetail(Long id) {
        EduKnowledgeContent content = contentMapper.selectById(id);
        if (content == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "知识内容不存在");
        }
        if (STATUS_REMOVED.equals(content.getStatus())) {
            throw new BizException(ErrorCode.KNOWLEDGE_REMOVED);
        }
        if (STATUS_FROZEN.equals(content.getStatus())) {
            throw new BizException(ErrorCode.FORBIDDEN, "该知识内容已冻结，暂不可访问");
        }
        return content;
    }

    @Override
    public List<EduKnowledgeContent> listRelated(Long knowledgePointId) {
        if (knowledgePointId == null) {
            return List.of();
        }
        // 关联知识点：直接命中 + 通过知识点关系表扩展到相邻知识点
        Set<Long> kpIds = new LinkedHashSet<>();
        kpIds.add(knowledgePointId);
        List<EduKnowledgeRelation> relations = relationMapper.selectList(
                new LambdaQueryWrapper<EduKnowledgeRelation>()
                        .eq(EduKnowledgeRelation::getFromKpId, knowledgePointId)
                        .or().eq(EduKnowledgeRelation::getToKpId, knowledgePointId));
        for (EduKnowledgeRelation rel : relations) {
            if (rel.getFromKpId() != null && !rel.getFromKpId().equals(knowledgePointId)) {
                kpIds.add(rel.getFromKpId());
            }
            if (rel.getToKpId() != null && !rel.getToKpId().equals(knowledgePointId)) {
                kpIds.add(rel.getToKpId());
            }
        }
        return contentMapper.selectList(new LambdaQueryWrapper<EduKnowledgeContent>()
                .in(EduKnowledgeContent::getKnowledgePointId, kpIds)
                .eq(EduKnowledgeContent::getStatus, STATUS_ACTIVE)
                .orderByDesc(EduKnowledgeContent::getId));
    }

    @Override
    @Transactional
    public void dispose(Long operatorId, Long id, String action) {
        // 安全修复：知识内容处置（冻结/恢复/移除）仅允许管理员执行，并记录操作人
        if (operatorId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        SysUser operator = userMapper.selectById(operatorId);
        if (operator == null || !"ADMIN".equals(operator.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可处置知识库内容");
        }
        EduKnowledgeContent content = contentMapper.selectById(id);
        if (content == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "知识内容不存在");
        }
        String act = action == null ? "" : action.trim().toUpperCase();
        String targetStatus;
        switch (act) {
            case "FREEZE":
                targetStatus = STATUS_FROZEN;
                break;
            case "UNFREEZE":
            case "RESTORE":
                targetStatus = STATUS_ACTIVE;
                break;
            case "REMOVE":
                targetStatus = STATUS_REMOVED;
                break;
            default:
                throw new BizException(ErrorCode.BAD_REQUEST,
                        "处置动作必须为 FREEZE / UNFREEZE(RESTORE) / REMOVE");
        }
        content.setStatus(targetStatus);
        contentMapper.updateById(content);

        SysAuditRecord record = new SysAuditRecord();
        record.setBizType("KNOWLEDGE_DISPOSE");
        record.setBizId(id);
        record.setOperatorId(operatorId);
        record.setSource("MANUAL");
        record.setAction(act);
        record.setDetail("知识内容处置：" + act);
        auditRecordMapper.insert(record);
    }

    private void saveVersionIfAbsent(Long contentId, Integer version, String title,
                                     String contentSnapshot, Integer sourceNoteVersion,
                                     LocalDateTime createdAt) {
        if (contentId == null) {
            return;
        }
        EduKnowledgeContentVersion exists = contentVersionMapper.selectOne(
                new LambdaQueryWrapper<EduKnowledgeContentVersion>()
                        .eq(EduKnowledgeContentVersion::getContentId, contentId)
                        .eq(EduKnowledgeContentVersion::getVersion, version)
                        .last("LIMIT 1"));
        if (exists != null) {
            return;
        }
        EduKnowledgeContentVersion history = new EduKnowledgeContentVersion();
        history.setContentId(contentId);
        history.setVersion(version);
        history.setTitle(title);
        history.setContentSnapshot(contentSnapshot);
        history.setSourceNoteVersion(sourceNoteVersion);
        history.setCreatedAt(createdAt);
        contentVersionMapper.insert(history);
    }

    /** 批量填充课程名（非表字段），供前端按课程分组展示 */
    private void fillCourseNames(List<EduKnowledgeContent> contents) {
        if (contents == null || contents.isEmpty()) {
            return;
        }
        Set<Long> courseIds = contents.stream().map(EduKnowledgeContent::getCourseId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (courseIds.isEmpty()) {
            return;
        }
        List<EduCourse> courses = courseMapper.selectBatchIds(courseIds);
        Map<Long, String> nameMap = courses.stream().collect(Collectors.toMap(
                EduCourse::getId,
                c -> c.getCourseName() == null ? "" : c.getCourseName(),
                (a, b) -> a));
        for (EduKnowledgeContent c : contents) {
            if (c.getCourseId() != null) {
                c.setCourseName(nameMap.get(c.getCourseId()));
            }
        }
    }

    /** AI 分析完成后沉淀知识点：按 (courseId, name) 幂等建知识点，并建立笔记-知识点关联 */
    @Override
    @Transactional
    public void ingestKnowledgePoints(Long noteId, Long courseId, List<String> pointNames) {
        if (pointNames == null || pointNames.isEmpty()) {
            return;
        }
        for (String raw : pointNames) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String name = raw.trim();
            if (name.length() > 150) {
                name = name.substring(0, 150);
            }
            // 按课程+名称查重（全局知识点用 courseId IS NULL）
            LambdaQueryWrapper<EduKnowledgePoint> kpQuery = new LambdaQueryWrapper<EduKnowledgePoint>()
                    .eq(EduKnowledgePoint::getKnowledgeName, name)
                    .eq(courseId != null, EduKnowledgePoint::getCourseId, courseId)
                    .isNull(courseId == null, EduKnowledgePoint::getCourseId);
            EduKnowledgePoint kp = knowledgePointMapper.selectOne(kpQuery.last("LIMIT 1"));
            if (kp == null) {
                kp = new EduKnowledgePoint();
                kp.setCourseId(courseId);
                kp.setKnowledgeName(name);
                kp.setDescription("AI 分析自动提取");
                kp.setCreatedAt(LocalDateTime.now());
                try {
                    knowledgePointMapper.insert(kp);
                } catch (org.springframework.dao.DuplicateKeyException ignored) {
                    // 并发下重复插入，重新查询
                    kp = knowledgePointMapper.selectOne(kpQuery.last("LIMIT 1"));
                    if (kp == null) {
                        continue;
                    }
                }
            }
            // 笔记-知识点关联（唯一键 uk_note_kp 幂等）
            Long kpId = kp.getId();
            Long exists = noteKnowledgeMapper.selectCount(new LambdaQueryWrapper<EduNoteKnowledge>()
                    .eq(EduNoteKnowledge::getNoteId, noteId)
                    .eq(EduNoteKnowledge::getKnowledgePointId, kpId));
            if (exists == null || exists == 0) {
                EduNoteKnowledge link = new EduNoteKnowledge();
                link.setNoteId(noteId);
                link.setKnowledgePointId(kpId);
                try {
                    noteKnowledgeMapper.insert(link);
                } catch (org.springframework.dao.DuplicateKeyException ignored) {
                    // 幂等
                }
            }
        }
    }

    /** 知识点列表：按课程过滤，courseId 为 null 返回全部 */
    @Override
    public List<EduKnowledgePoint> listKnowledgePoints(Long courseId) {
        LambdaQueryWrapper<EduKnowledgePoint> q = new LambdaQueryWrapper<EduKnowledgePoint>()
                .eq(courseId != null, EduKnowledgePoint::getCourseId, courseId)
                .orderByAsc(EduKnowledgePoint::getKnowledgeName);
        return knowledgePointMapper.selectList(q);
    }

    private Long resolveCourseId(Long offeringId) {
        if (offeringId == null) {
            return null;
        }
        EduCourseOffering offering = offeringMapper.selectById(offeringId);
        return offering == null ? null : offering.getCourseId();
    }
}
