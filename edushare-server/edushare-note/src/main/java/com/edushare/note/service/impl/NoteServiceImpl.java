package com.edushare.note.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.page.PageResult;
import com.edushare.course.entity.EduCourse;
import com.edushare.course.entity.EduCourseMember;
import com.edushare.course.entity.EduCourseOffering;
import com.edushare.course.mapper.EduCourseMapper;
import com.edushare.course.mapper.EduCourseMemberMapper;
import com.edushare.course.mapper.EduCourseOfferingMapper;
import com.edushare.note.dto.*;
import com.edushare.note.entity.*;
import com.edushare.note.event.NoteCommentEvent;
import com.edushare.note.event.ContentReviewRequestedEvent;
import com.edushare.note.event.ContentReviewResultEvent;
import com.edushare.note.mapper.*;
import com.edushare.note.service.NoteService;
import com.edushare.system.entity.SysUser;
import com.edushare.system.entity.EduUserBehavior;
import com.edushare.system.mapper.SysUserMapper;
import com.edushare.system.mapper.EduUserBehaviorMapper;
import com.edushare.system.service.OperationLogService;
import com.edushare.note.service.ContentReviewQueueService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Collections;
import java.util.stream.Collectors;

/**
 * 笔记与互动业务实现（T05）。
 *
 * 业务规则：个人笔记默认私有，仅拥有者可见；主动分享后进入审核，审核通过才进入课程共享空间；
 * 修改产生新版本快照；已入库内容长期保存，删除笔记只做逻辑删除、不动知识库。
 */
@Service
public class NoteServiceImpl implements NoteService {

    private final EduNoteMapper noteMapper;
    private final EduNoteVersionMapper versionMapper;
    private final EduNoteCommentMapper commentMapper;
    private final EduNoteLikeMapper likeMapper;
    private final EduNoteFavoriteMapper favoriteMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final SysUserMapper userMapper;
    private final EduCourseOfferingMapper courseOfferingMapper;
    private final EduCourseMapper courseMapper;
    private final EduCourseMemberMapper courseMemberMapper;
    private final EduUserBehaviorMapper behaviorMapper;
    private final OperationLogService operationLogService;
    private final ContentReviewQueueService reviewQueueService;

    public NoteServiceImpl(EduNoteMapper noteMapper,
                           EduNoteVersionMapper versionMapper,
                           EduNoteCommentMapper commentMapper,
                           EduNoteLikeMapper likeMapper,
                           EduNoteFavoriteMapper favoriteMapper,
                           ApplicationEventPublisher eventPublisher,
                           SysUserMapper userMapper,
                           EduCourseOfferingMapper courseOfferingMapper,
                           EduCourseMapper courseMapper,
                           EduCourseMemberMapper courseMemberMapper,
                           EduUserBehaviorMapper behaviorMapper,
                           OperationLogService operationLogService,
                           ContentReviewQueueService reviewQueueService) {
        this.noteMapper = noteMapper;
        this.versionMapper = versionMapper;
        this.commentMapper = commentMapper;
        this.likeMapper = likeMapper;
        this.favoriteMapper = favoriteMapper;
        this.eventPublisher = eventPublisher;
        this.userMapper = userMapper;
        this.courseOfferingMapper = courseOfferingMapper;
        this.courseMapper = courseMapper;
        this.courseMemberMapper = courseMemberMapper;
        this.behaviorMapper = behaviorMapper;
        this.operationLogService = operationLogService;
        this.reviewQueueService = reviewQueueService;
    }

    @Override
    @Transactional
    public EduNote createNote(Long userId, NoteCreateRequest request) {
        requireLogin(userId);
        EduNote note = new EduNote();
        // V6 架构：OTHER 归属无需课程，COURSE 归属必须校验开课实例与课程成员资格
        if ("OTHER".equals(request.getScopeType())) {
            note.setScopeType("OTHER");
            note.setOfferingId(null);
            note.setCourseId(null);
        } else {
            Long offeringId = request.getOfferingId();
            if (offeringId == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "课程笔记必须选择开课实例");
            }
            EduCourseOffering offering = courseOfferingMapper.selectById(offeringId);
            if (offering == null) {
                throw new BizException(ErrorCode.NOTE_NOT_FOUND, "开课实例不存在");
            }
            // status=1 表示在架；其它状态（含已归档）均不允许提交课程笔记
            if (!Integer.valueOf(1).equals(offering.getStatus())) {
                throw new BizException(ErrorCode.BAD_REQUEST, "课程已归档，不能提交笔记");
            }
            EduCourseMember member = courseMemberMapper.selectOne(new LambdaQueryWrapper<EduCourseMember>()
                    .eq(EduCourseMember::getOfferingId, offeringId)
                    .eq(EduCourseMember::getUserId, userId)
                    .eq(EduCourseMember::getStatus, 1));
            if (member == null) {
                throw new BizException(ErrorCode.NOTE_NO_PERMISSION, "未加入该课程，不能提交课程笔记");
            }
            note.setScopeType("COURSE");
            note.setOfferingId(offeringId);
            note.setCourseId(offering.getCourseId());
        }
        note.setUserId(userId);
        note.setTitle(request.getTitle());
        note.setContent(request.getContent());
        note.setTopics(request.getTopics());
        boolean share = Boolean.TRUE.equals(request.getShare());
        // 默认私有；主动分享也只进入待审核的共享态，不直接公开
        note.setVisibility(share ? "SHARED" : "PRIVATE");
        note.setAuditStatus(share ? "PENDING" : "NONE");
        note.setKnowledgeStatus("NONE");
        note.setCurrentVersion(1);
        note.setDeleted(0);
        note.setCreatedAt(LocalDateTime.now());
        note.setUpdatedAt(LocalDateTime.now());
        noteMapper.insert(note);

        // 初始版本快照
        EduNoteVersion version = new EduNoteVersion();
        version.setNoteId(note.getId());
        version.setVersion(1);
        version.setContentSnapshot(request.getContent());
        version.setCreatedAt(LocalDateTime.now());
        versionMapper.insert(version);

        SysUser author = userMapper.selectById(userId);
        operationLogService.record(userId, author == null ? null : author.getUsername(),
                "笔记", share ? "发布笔记" : "保存笔记草稿", true, "笔记ID=" + note.getId());
        if (share) {
            // AI 优先自动审核：事务提交后异步判定，判不准才进人工队列
            eventPublisher.publishEvent(new ContentReviewRequestedEvent("NOTE_SHARE", note.getId()));
            // 给作者发“已提交审核”通知
            eventPublisher.publishEvent(new ContentReviewResultEvent("NOTE_SHARE", note.getId(), userId, note.getTitle(), "PENDING", null));
        }
        return note;
    }

    @Override
    public EduNote getNote(Long userId, Long noteId) {
        requireLogin(userId);
        EduNote note = noteMapper.selectById(noteId);
        if (note == null) {
            throw new BizException(ErrorCode.NOTE_NOT_FOUND, "笔记不存在");
        }
        // 私有笔记仅拥有者可访问；共享笔记需审核通过
        if (!Objects.equals(userId, note.getUserId())) {
            boolean sharedApproved = "SHARED".equals(note.getVisibility())
                    && "APPROVED".equals(note.getAuditStatus());
            if (!sharedApproved) {
                throw new BizException(ErrorCode.NOTE_NO_PERMISSION, "无权访问该笔记");
            }
        }
        fillLikeState(userId, List.of(note));
        fillAuthorInfo(List.of(note));
        // 注意：VIEW 埋点不在 getNote 内——getNote 也被 favorite/like/comments 等内部复用做可见性校验，
        // 在这里记会重复计数。真正的浏览埋点由 Controller 的详情接口单独调用 recordView。
        return note;
    }

    @Override
    public void recordView(Long userId, Long noteId) {
        if (userId == null || noteId == null) {
            return;
        }
        recordBehavior(userId, "VIEW", "NOTE", noteId);
    }

    /** 记录学习行为（失败静默，不影响主业务）。 */
    private void recordBehavior(Long userId, String behaviorType, String targetType, Long targetId) {
        try {
            EduUserBehavior b = new EduUserBehavior();
            b.setUserId(userId);
            b.setBehaviorType(behaviorType);
            b.setTargetType(targetType);
            b.setTargetId(targetId);
            b.setCreatedAt(LocalDateTime.now());
            behaviorMapper.insert(b);
        } catch (Exception ignored) {
            // 行为记录失败不影响主流程
        }
    }

    /**
     * 依据用户真实学习行为（浏览/收藏/掌握）统计兴趣开课实例权重。
     * targetId 为笔记 id，需回查笔记得到 offeringId；权重：浏览1/收藏3/掌握5，反映兴趣强度而非凭空推断。
     */
    private Map<Long, Integer> buildInterestByOffering(Long userId) {
        Map<Long, Integer> weight = new HashMap<>();
        List<EduUserBehavior> behaviors = behaviorMapper.selectList(new LambdaQueryWrapper<EduUserBehavior>()
                .eq(EduUserBehavior::getUserId, userId)
                .eq(EduUserBehavior::getTargetType, "NOTE")
                .in(EduUserBehavior::getBehaviorType, "VIEW", "COLLECT", "MASTERY"));
        if (behaviors == null || behaviors.isEmpty()) {
            return weight;
        }
        // 收集行为涉及的笔记 id → 批量回查 offeringId（避免逐条查询）
        Set<Long> noteIds = new HashSet<>();
        for (EduUserBehavior b : behaviors) {
            if (b.getTargetId() != null) {
                noteIds.add(b.getTargetId());
            }
        }
        if (noteIds.isEmpty()) {
            return weight;
        }
        Map<Long, Long> offeringByNote = new HashMap<>();
        for (EduNote n : noteMapper.selectBatchIds(noteIds)) {
            if (n.getOfferingId() != null) {
                offeringByNote.put(n.getId(), n.getOfferingId());
            }
        }
        for (EduUserBehavior b : behaviors) {
            Long offeringId = offeringByNote.get(b.getTargetId());
            if (offeringId == null) {
                continue;
            }
            int w = "MASTERY".equals(b.getBehaviorType()) ? 5
                    : "COLLECT".equals(b.getBehaviorType()) ? 3 : 1;
            weight.merge(offeringId, w, Integer::sum);
        }
        return weight;
    }

    @Override
    @Transactional
    public EduNote updateNote(Long userId, Long noteId, NoteUpdateRequest request) {
        EduNote note = requireOwnedNote(userId, noteId);
        int nextVersion = (note.getCurrentVersion() == null ? 1 : note.getCurrentVersion()) + 1;

        EduNoteVersion version = new EduNoteVersion();
        version.setNoteId(noteId);
        version.setVersion(nextVersion);
        version.setContentSnapshot(request.getContent());
        version.setCreatedAt(LocalDateTime.now());
        versionMapper.insert(version);

        note.setTitle(request.getTitle());
        note.setContent(request.getContent());
        note.setTopics(request.getTopics());
        note.setCurrentVersion(nextVersion);
        // 编辑时分享开关：私密转公开需进入审核；关闭分享则撤回为私有
        boolean shareChangedToPublic = false;
        if (request.getShare() != null) {
            if (request.getShare()) {
                if (!"SHARED".equals(note.getVisibility()) || "REJECTED".equals(note.getAuditStatus())) {
                    note.setVisibility("SHARED");
                    note.setAuditStatus("PENDING");
                    shareChangedToPublic = true;
                }
            } else if ("SHARED".equals(note.getVisibility())) {
                note.setVisibility("PRIVATE");
                note.setAuditStatus("NONE");
            }
        }
        // 已审核通过的共享笔记一旦修改内容，必须退回 PENDING 重新审核，
        // 否则用户可先通过审核再替换成任意内容对外发布或入库。
        boolean needReview = "SHARED".equals(note.getVisibility()) && "APPROVED".equals(note.getAuditStatus());
        if (needReview) {
            note.setAuditStatus("PENDING");
        }
        note.setUpdatedAt(LocalDateTime.now());
        noteMapper.updateById(note);
        if (needReview || shareChangedToPublic) {
            // 内容变更或新转公开后触发 AI 自动审核
            eventPublisher.publishEvent(new ContentReviewRequestedEvent("NOTE_SHARE", note.getId()));
            eventPublisher.publishEvent(new ContentReviewResultEvent("NOTE_SHARE", note.getId(), userId, note.getTitle(), "PENDING", null));
        }
        return note;
    }

    @Override
    @Transactional
    public void deleteNote(Long userId, Long noteId) {
        requireOwnedNote(userId, noteId);
        // MyBatis-Plus 逻辑删除：deleted=1；不动 knowledge_status，已入库内容长期保存
        noteMapper.deleteById(noteId);
    }

    @Override
    @Transactional
    public void shareNote(Long userId, Long noteId) {
        EduNote note = requireOwnedNote(userId, noteId);
        note.setVisibility("SHARED");
        note.setAuditStatus("PENDING");
        note.setUpdatedAt(LocalDateTime.now());
        noteMapper.updateById(note);
        // AI 优先自动审核：事务提交后异步判定，判不准才进人工队列
        eventPublisher.publishEvent(new ContentReviewRequestedEvent("NOTE_SHARE", note.getId()));
        eventPublisher.publishEvent(new ContentReviewResultEvent("NOTE_SHARE", note.getId(), userId, note.getTitle(), "PENDING", null));
    }

    @Override
    public void favorite(Long userId, Long noteId) {
        requireLogin(userId);
        getNote(userId, noteId); // 可访问才可收藏
        Long exists = favoriteMapper.selectCount(new LambdaQueryWrapper<EduNoteFavorite>()
                .eq(EduNoteFavorite::getNoteId, noteId)
                .eq(EduNoteFavorite::getUserId, userId));
        if (exists != null && exists > 0) {
            return; // 幂等
        }
        EduNoteFavorite favorite = new EduNoteFavorite();
        favorite.setNoteId(noteId);
        favorite.setUserId(userId);
        favorite.setCreatedAt(LocalDateTime.now());
        try {
            favoriteMapper.insert(favorite);
            recordBehavior(userId, "COLLECT", "NOTE", noteId);
        } catch (DuplicateKeyException ignored) {
            // 并发下唯一键 (note_id,user_id) 冲突：视为幂等成功
        }
    }

    @Override
    public void unfavorite(Long userId, Long noteId) {
        requireLogin(userId);
        favoriteMapper.delete(new LambdaQueryWrapper<EduNoteFavorite>()
                .eq(EduNoteFavorite::getNoteId, noteId)
                .eq(EduNoteFavorite::getUserId, userId));
    }

    @Override
    @Transactional
    public void setMasteredStatus(Long userId, Long noteId, String status) {
        requireLogin(userId);
        if (status == null || !(status.equals("NONE") || status.equals("MASTERED") || status.equals("UNMASTERED"))) {
            throw new BizException(ErrorCode.BAD_REQUEST, "掌握状态必须是 NONE / MASTERED / UNMASTERED");
        }
        EduNoteFavorite favorite = favoriteMapper.selectOne(new LambdaQueryWrapper<EduNoteFavorite>()
                .eq(EduNoteFavorite::getNoteId, noteId)
                .eq(EduNoteFavorite::getUserId, userId));
        if (favorite == null) {
            // 掌握状态面向所有可访问笔记（含本人私有笔记）：无需先手动收藏，自动补一条收藏记录承载掌握标记
            getNote(userId, noteId);
            favorite = new EduNoteFavorite();
            favorite.setNoteId(noteId);
            favorite.setUserId(userId);
            favorite.setCreatedAt(LocalDateTime.now());
            favorite.setMasteredStatus(status);
            try {
                favoriteMapper.insert(favorite);
            } catch (DuplicateKeyException ignored) {
                favorite = favoriteMapper.selectOne(new LambdaQueryWrapper<EduNoteFavorite>()
                        .eq(EduNoteFavorite::getNoteId, noteId)
                        .eq(EduNoteFavorite::getUserId, userId));
                if (favorite != null) {
                    favorite.setMasteredStatus(status);
                    favoriteMapper.updateById(favorite);
                }
            }
        } else {
            favorite.setMasteredStatus(status);
            favoriteMapper.updateById(favorite);
        }
        recordBehavior(userId, "MASTERY", "NOTE", noteId);
    }

    @Override
    public com.edushare.note.dto.FavoriteStatusResponse favoriteStatus(Long userId, Long noteId) {
        requireLogin(userId);
        com.edushare.note.dto.FavoriteStatusResponse resp = new com.edushare.note.dto.FavoriteStatusResponse();
        EduNoteFavorite favorite = favoriteMapper.selectOne(new LambdaQueryWrapper<EduNoteFavorite>()
                .eq(EduNoteFavorite::getNoteId, noteId)
                .eq(EduNoteFavorite::getUserId, userId));
        resp.setFavorite(favorite != null);
        resp.setMasteredStatus(favorite == null || favorite.getMasteredStatus() == null
                ? "NONE" : favorite.getMasteredStatus());
        return resp;
    }

    @Override
    public void like(Long userId, Long noteId, boolean like) {
        requireLogin(userId);
        getNote(userId, noteId); // 可访问才可点赞
        if (like) {
            Long exists = likeMapper.selectCount(new LambdaQueryWrapper<EduNoteLike>()
                    .eq(EduNoteLike::getNoteId, noteId)
                    .eq(EduNoteLike::getUserId, userId));
            if (exists != null && exists > 0) {
                return; // 幂等
            }
            EduNoteLike entity = new EduNoteLike();
            entity.setNoteId(noteId);
            entity.setUserId(userId);
            entity.setCreatedAt(LocalDateTime.now());
            try {
                likeMapper.insert(entity);
            } catch (DuplicateKeyException ignored) {
                // 并发下唯一键 (note_id,user_id) 冲突：视为幂等成功
            }
        } else {
            likeMapper.delete(new LambdaQueryWrapper<EduNoteLike>()
                    .eq(EduNoteLike::getNoteId, noteId)
                    .eq(EduNoteLike::getUserId, userId));
        }
    }

    @Override
    @Transactional
    public EduNoteComment addComment(Long userId, Long noteId, CommentRequest request) {
        requireLogin(userId);
        getNote(userId, noteId); // 可访问才可评论
        String content = request.getContent() == null ? "" : request.getContent().trim();
        String imageUrl = request.getImageUrl() == null ? null : request.getImageUrl().trim();
        if (content.isEmpty() && (imageUrl == null || imageUrl.isEmpty())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "评论内容或图片不能同时为空");
        }
        // 楼中楼：parentId 非空时，父评论必须存在、未被删除且属于同一篇笔记
        Long parentId = request.getParentId();
        if (parentId != null) {
            EduNoteComment parent = commentMapper.selectOne(new LambdaQueryWrapper<EduNoteComment>()
                    .eq(EduNoteComment::getId, parentId)
                    .eq(EduNoteComment::getNoteId, noteId)
                    .eq(EduNoteComment::getDeleted, 0));
            if (parent == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "父评论不存在或不属于该笔记");
            }
        }
        EduNoteComment comment = new EduNoteComment();
        comment.setNoteId(noteId);
        comment.setUserId(userId);
        comment.setParentId(parentId);
        comment.setContent(content);
        comment.setImageUrl(imageUrl == null || imageUrl.isEmpty() ? null : imageUrl);
        comment.setDeleted(0);
        comment.setCreatedAt(LocalDateTime.now());
        commentMapper.insert(comment);
        // 回填当前用户昵称/头像（只用于返回体展示，不落库）
        com.edushare.system.entity.SysUser author = userMapper.selectById(userId);
        if (author != null) {
            comment.setAuthorNickname(author.getNickname());
            comment.setAuthorAvatar(author.getAvatar());
        }
        // 发布新评论事件：通知模块在事务提交后给插眼者（排除评论者自己）生成站内提醒
        eventPublisher.publishEvent(new NoteCommentEvent(userId, noteId, comment.getId(),
                content.isEmpty() ? "[图片]" : content));
        return comment;
    }

    @Override
    public List<EduNoteComment> listComments(Long userId, Long noteId) {
        getNote(userId, noteId); // 复用可见性校验：私有仅拥有者、他人仅 SHARED+APPROVED
        List<EduNoteComment> comments = commentMapper.selectList(new LambdaQueryWrapper<EduNoteComment>()
                .eq(EduNoteComment::getNoteId, noteId)
                .eq(EduNoteComment::getDeleted, 0)
                .orderByAsc(EduNoteComment::getCreatedAt));
        // 批量回填评论作者昵称/头像（避免逐条查用户 N+1）
        fillCommentAuthors(comments);
        return comments;
    }

    @Override
    @Transactional
    public void deleteComment(Long userId, Long noteId, Long commentId) {
        requireLogin(userId);
        EduNoteComment comment = commentMapper.selectById(commentId);
        if (comment == null || !Objects.equals(comment.getNoteId(), noteId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "评论不存在");
        }
        // 评论作者本人可删自己的评论；笔记作者可删本笔记下的任意评论
        EduNote note = noteMapper.selectById(noteId);
        boolean noteOwner = note != null && Objects.equals(userId, note.getUserId());
        if (!Objects.equals(userId, comment.getUserId()) && !noteOwner) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权删除该评论");
        }
        commentMapper.deleteById(commentId);
        // 一并删除楼中楼子评论，避免孤儿回复残留
        commentMapper.delete(new LambdaQueryWrapper<EduNoteComment>()
                .eq(EduNoteComment::getParentId, commentId));
    }

    /** 批量回填评论作者昵称/头像 */
    private void fillCommentAuthors(List<EduNoteComment> comments) {
        if (comments == null || comments.isEmpty()) return;
        Set<Long> userIds = comments.stream().map(EduNoteComment::getUserId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (userIds.isEmpty()) return;
        Map<Long, com.edushare.system.entity.SysUser> users = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(com.edushare.system.entity.SysUser::getId, u -> u, (a, b) -> a));
        for (EduNoteComment c : comments) {
            com.edushare.system.entity.SysUser u = users.get(c.getUserId());
            if (u != null) {
                c.setAuthorNickname(u.getNickname());
                c.setAuthorAvatar(u.getAvatar());
            }
        }
    }  

    @Override
    public PageResult<EduNote> search(Long userId, NoteQueryRequest request) {
        requireLogin(userId);
        LambdaQueryWrapper<EduNote> query = new LambdaQueryWrapper<>();
        if (request.getOfferingId() != null) {
            query.eq(EduNote::getOfferingId, request.getOfferingId());
        }
        // 注：edu_note 表无 chapter_id/knowledge_point_id 列，暂不支持按章节/知识点直接过滤；
        // 需要时经 edu_note_knowledge 关联表二次筛选（当前 UI 未使用该筛选项）。
        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            query.like(EduNote::getTitle, request.getTitle());
        }
        query.orderByDesc(EduNote::getCreatedAt);
        List<EduNote> all = noteMapper.selectList(query);

        // 学校过滤（需求9）：onlySchool=true 时仅保留开课实例所属学校 == 当前用户认证学校的笔记。
        // certSchoolId 为 null（未认证用户）时跳过过滤，避免误伤。
        boolean onlySchool = Boolean.TRUE.equals(request.getOnlySchool());
        Long certSchoolId = null;
        Map<Long, Long> offeringSchoolById = Map.of();
        Map<Long, Long> courseSchoolById = Map.of();
        if (onlySchool && userId != null) {
            SysUser currentUser = userMapper.selectById(userId);
            certSchoolId = currentUser == null ? null : currentUser.getCertSchoolId();
            if (certSchoolId != null) {
                List<Long> offeringIds = all.stream()
                        .map(EduNote::getOfferingId)
                        .filter(Objects::nonNull)
                        .distinct()
                        .collect(Collectors.toList());
                if (!offeringIds.isEmpty()) {
                    List<EduCourseOffering> offerings = courseOfferingMapper.selectBatchIds(offeringIds);
                    offeringSchoolById = offerings.stream()
                            .filter(o -> o.getSchoolId() != null)
                            .collect(Collectors.toMap(EduCourseOffering::getId,
                                    EduCourseOffering::getSchoolId, (a, b) -> a));
                    List<Long> courseIds = offerings.stream()
                            .map(EduCourseOffering::getCourseId)
                            .filter(Objects::nonNull)
                            .distinct()
                            .collect(Collectors.toList());
                    if (!courseIds.isEmpty()) {
                        List<EduCourse> courses = courseMapper.selectBatchIds(courseIds);
                        courseSchoolById = courses.stream()
                                .filter(c -> c.getSchoolId() != null)
                                .collect(Collectors.toMap(EduCourse::getId,
                                        EduCourse::getSchoolId, (a, b) -> a));
                    }
                }
            }
        }

        // likedOnly=true 时，先取当前用户点赞过的笔记 id 集合，仅在这些笔记中筛选
        Set<Long> likedNoteIds = null;
        if (Boolean.TRUE.equals(request.getLikedOnly()) && userId != null) {
            List<EduNoteLike> myLikes = likeMapper.selectList(new LambdaQueryWrapper<EduNoteLike>()
                    .eq(EduNoteLike::getUserId, userId)
                    .select(EduNoteLike::getNoteId));
            likedNoteIds = myLikes == null ? Set.of() : myLikes.stream()
                    .map(EduNoteLike::getNoteId).filter(Objects::nonNull).collect(Collectors.toSet());
        }

        // 只暴露：共享且审核通过的笔记 + 关键词命中（标题/正文）
        String keyword = request.getKeyword();
        List<EduNote> visible = new ArrayList<>();
        for (EduNote note : all) {
            // 可见性：自己的笔记（含私有）永远可见；他人的仅共享且审核通过可见
            boolean mine = Objects.equals(userId, note.getUserId());
            boolean sharedApproved = "SHARED".equals(note.getVisibility())
                    && "APPROVED".equals(note.getAuditStatus());
            if (Boolean.TRUE.equals(request.getMineOnly())) {
                // 需求7：mineOnly=true 时只看自己的笔记（含私有）
                if (!mine) {
                    continue;
                }
            } else if (!mine && !sharedApproved) {
                continue;
            }
            // onlySchool 过滤：开课实例或课程主体归属本校，或本人发布的笔记均可在本校搜到
            if (onlySchool && certSchoolId != null && !Objects.equals(userId, note.getUserId())) {
                Long schoolId = note.getOfferingId() == null ? null : offeringSchoolById.get(note.getOfferingId());
                if (schoolId == null && note.getCourseId() != null) {
                    schoolId = courseSchoolById.get(note.getCourseId());
                }
                if (!certSchoolId.equals(schoolId)) {
                    continue;
                }
            }
            if (keyword != null && !keyword.isBlank()) {
                boolean hit = (note.getTitle() != null && note.getTitle().contains(keyword))
                        || (note.getContent() != null && note.getContent().contains(keyword));
                if (!hit) {
                    continue;
                }
            }
            if (likedNoteIds != null && !likedNoteIds.contains(note.getId())) {
                continue;
            }
            visible.add(note);
        }

        // 随机展示：首页推荐流每次刷新返回新的笔记顺序（不改动持久数据）。
        if ("RANDOM".equalsIgnoreCase(request.getSortBy())) {
            Collections.shuffle(visible);
        }

        // 智能推荐：基于真实学习行为（浏览/收藏/掌握）加权排序，不用单纯按时间。
        // 仅用用户自己的客观行为得出兴趣开课实例，向同实例下未浏览笔记扩散；无行为时保持时间序。
        if ("RECOMMEND".equalsIgnoreCase(request.getSortBy())) {
            Map<Long, Integer> interestByOffering = buildInterestByOffering(userId);
            if (!interestByOffering.isEmpty()) {
                Map<Long, Integer> scoreRef = interestByOffering;
                visible.sort((a, b) -> {
                    int sa = scoreRef.getOrDefault(a.getOfferingId(), 0);
                    int sb = scoreRef.getOrDefault(b.getOfferingId(), 0);
                    return Integer.compare(sb, sa); // 兴趣开课实例权重高在前，同权重保持时间序
                });
            }
        }

        int page = request.getPage() == null || request.getPage() < 1 ? 1 : request.getPage();
        int size = request.getSize() == null || request.getSize() < 1 ? 20 : Math.min(request.getSize(), 200);
        int total = visible.size();
        // 用 long 计算 offset 防止 (page-1)*size 整数溢出导致 subList 负下标
        long offsetLong = (long) (page - 1) * size;
        int from = offsetLong >= total ? total : (int) offsetLong;
        int to = Math.min(from + size, total);
        List<EduNote> pageItems = visible.subList(from, to);
        fillLikeState(userId, pageItems);
        fillAuthorInfo(pageItems);
        return PageResult.of(pageItems, total, page, size);
    }

    @Override
    public List<EduNote> listPublicNotesByAuthor(Long authorId, Long viewerId) {
        if (authorId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "作者 ID 不能为空");
        }
        List<EduNote> notes = noteMapper.selectList(new LambdaQueryWrapper<EduNote>()
                .eq(EduNote::getUserId, authorId)
                .eq(EduNote::getVisibility, "SHARED")
                .eq(EduNote::getAuditStatus, "APPROVED")
                .eq(EduNote::getDeleted, 0)
                .orderByDesc(EduNote::getCreatedAt));
        fillLikeState(viewerId, notes);
        fillAuthorInfo(notes);
        return notes;
    }

    /**
     * 填充笔记作者派生字段：authorAvatar / authorNickname。
     * 先收集 userId 去重，按 userId 批量查 sys_user（避免 N+1），再回填到每条笔记。
     */
    private void fillAuthorInfo(List<EduNote> notes) {
        if (notes == null || notes.isEmpty()) {
            return;
        }
        List<Long> userIds = notes.stream().map(EduNote::getUserId)
                .filter(Objects::nonNull).distinct().toList();
        if (userIds.isEmpty()) {
            return;
        }
        Map<Long, SysUser> userMap = new HashMap<>();
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .in(SysUser::getId, userIds));
        if (users != null) {
            for (SysUser user : users) {
                userMap.put(user.getId(), user);
            }
        }
        for (EduNote note : notes) {
            SysUser user = userMap.get(note.getUserId());
            if (user == null) {
                continue;
            }
            note.setAuthorAvatar(user.getAvatar());
            String nickname = user.getNickname();
            if (nickname == null || nickname.isBlank()) {
                nickname = user.getUsername();
            }
            note.setAuthorNickname(nickname);
        }
    }

    /**
     * 填充笔记点赞派生字段：当前用户是否已点赞 + 点赞总数。
     * 当前用户已点赞集合一次性查出；点赞总数按笔记逐条统计（列表规模有限，实现简单）。
     */
    private void fillLikeState(Long userId, List<EduNote> notes) {
        if (notes == null || notes.isEmpty()) {
            return;
        }
        List<Long> noteIds = notes.stream().map(EduNote::getId).filter(Objects::nonNull).toList();
        if (noteIds.isEmpty()) {
            return;
        }
        // 当前用户已点赞的笔记集合
        Set<Long> likedIds = new HashSet<>();
        if (userId != null) {
            List<EduNoteLike> mine = likeMapper.selectList(new LambdaQueryWrapper<EduNoteLike>()
                    .eq(EduNoteLike::getUserId, userId)
                    .in(EduNoteLike::getNoteId, noteIds));
            for (EduNoteLike like : mine) {
                likedIds.add(like.getNoteId());
            }
        }
        // 点赞总数：一次 GROUP BY 批量查询，避免逐条 count 的 N+1
        Map<Long, Long> likeCounts = new HashMap<>();
        for (Map<String, Object> row : likeMapper.selectMaps(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<EduNoteLike>()
                        .select("note_id", "COUNT(*) AS cnt")
                        .in("note_id", noteIds)
                        .groupBy("note_id"))) {
            Object nid = row.get("note_id");
            Object cnt = row.get("cnt");
            if (nid != null) {
                likeCounts.put(((Number) nid).longValue(), cnt == null ? 0L : ((Number) cnt).longValue());
            }
        }
        for (EduNote note : notes) {
            Long cnt = likeCounts.get(note.getId());
            note.setLiked(likedIds.contains(note.getId()));
            note.setLikeCount(cnt == null ? 0L : cnt);
        }
    }

    /** 仅拥有者可操作，否则 NOTE_NO_PERMISSION */
    private EduNote requireOwnedNote(Long userId, Long noteId) {
        requireLogin(userId);
        EduNote note = noteMapper.selectById(noteId);
        if (note == null) {
            throw new BizException(ErrorCode.NOTE_NOT_FOUND, "笔记不存在");
        }
        if (!Objects.equals(userId, note.getUserId())) {
            throw new BizException(ErrorCode.NOTE_NO_PERMISSION, "无权修改或删除该笔记");
        }
        return note;
    }

    private void requireLogin(Long userId) {
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
    }
}
