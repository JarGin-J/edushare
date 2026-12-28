package com.edushare.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.ai.dto.ChatMessageDto;
import com.edushare.ai.dto.ChatSendResponse;
import com.edushare.ai.dto.ChatSessionDto;
import com.edushare.ai.entity.AiChatMessage;
import com.edushare.ai.entity.AiChatSession;
import com.edushare.ai.mapper.AiChatMessageMapper;
import com.edushare.ai.mapper.AiChatSessionMapper;
import com.edushare.ai.provider.AiProvider;
import com.edushare.ai.service.AiChatService;
import com.edushare.ai.service.AiContentRecordService;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.course.entity.EduCourse;
import com.edushare.course.entity.EduCourseMember;
import com.edushare.course.entity.EduCourseOffering;
import com.edushare.course.mapper.EduCourseMapper;
import com.edushare.course.mapper.EduCourseMemberMapper;
import com.edushare.course.mapper.EduCourseOfferingMapper;
import com.edushare.knowledge.dto.KnowledgeQueryRequest;
import com.edushare.knowledge.entity.EduFavoriteItem;
import com.edushare.knowledge.entity.EduKnowledgeContent;
import com.edushare.knowledge.entity.EduKnowledgeFavorite;
import com.edushare.knowledge.mapper.EduFavoriteItemMapper;
import com.edushare.knowledge.mapper.EduKnowledgeContentMapper;
import com.edushare.knowledge.mapper.EduKnowledgeFavoriteMapper;
import com.edushare.knowledge.service.KnowledgeService;
import com.edushare.note.entity.CampusPost;
import com.edushare.note.entity.EduNote;
import com.edushare.note.entity.EduNoteComment;
import com.edushare.note.entity.EduNoteFavorite;
import com.edushare.note.entity.EduNoteLike;
import com.edushare.note.mapper.CampusPostMapper;
import com.edushare.note.mapper.EduNoteCommentMapper;
import com.edushare.note.mapper.EduNoteFavoriteMapper;
import com.edushare.note.mapper.EduNoteLikeMapper;
import com.edushare.note.mapper.EduNoteMapper;
import com.edushare.notification.entity.EduNotification;
import com.edushare.notification.mapper.EduNotificationMapper;
import com.edushare.system.entity.EduSchool;
import com.edushare.system.entity.EduUserBehavior;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.EduSchoolMapper;
import com.edushare.system.mapper.EduUserBehaviorMapper;
import com.edushare.system.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** AI 学习问答服务实现（阶段七） */
@Service
public class AiChatServiceImpl implements AiChatService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String ROLE_USER = "USER";
    private static final String ROLE_ASSISTANT = "ASSISTANT";

    private final AiChatSessionMapper sessionMapper;
    private final AiChatMessageMapper messageMapper;
    private final AiProvider aiProvider;
    private final SysUserMapper userMapper;
    private final EduSchoolMapper schoolMapper;
    private final EduCourseMapper courseMapper;
    private final EduCourseOfferingMapper offeringMapper;
    private final EduCourseMemberMapper courseMemberMapper;
    private final EduNoteMapper noteMapper;
    private final EduNoteLikeMapper noteLikeMapper;
    private final EduNoteFavoriteMapper noteFavoriteMapper;
    private final EduNoteCommentMapper commentMapper;
    private final EduNotificationMapper notificationMapper;
    private final CampusPostMapper campusPostMapper;
    private final EduUserBehaviorMapper behaviorMapper;
    private final EduKnowledgeFavoriteMapper favoriteFolderMapper;
    private final EduFavoriteItemMapper favoriteItemMapper;
    private final EduKnowledgeContentMapper knowledgeContentMapper;
    private final KnowledgeService knowledgeService;
    private final com.edushare.ai.service.AiContentCacheService contentCache;
    private final AiContentRecordService recordService;

    public AiChatServiceImpl(AiChatSessionMapper sessionMapper,
                             AiChatMessageMapper messageMapper,
                             AiProvider aiProvider,
                             SysUserMapper userMapper,
                             EduSchoolMapper schoolMapper,
                             EduCourseMapper courseMapper,
                             EduCourseOfferingMapper offeringMapper,
                             EduCourseMemberMapper courseMemberMapper,
                             EduNoteMapper noteMapper,
                             EduNoteLikeMapper noteLikeMapper,
                             EduNoteFavoriteMapper noteFavoriteMapper,
                             EduNoteCommentMapper commentMapper,
                             EduNotificationMapper notificationMapper,
                             CampusPostMapper campusPostMapper,
                             EduUserBehaviorMapper behaviorMapper,
                             EduKnowledgeFavoriteMapper favoriteFolderMapper,
                             EduFavoriteItemMapper favoriteItemMapper,
                             EduKnowledgeContentMapper knowledgeContentMapper,
                             KnowledgeService knowledgeService,
                             com.edushare.ai.service.AiContentCacheService contentCache,
                             AiContentRecordService recordService) {
        this.sessionMapper = sessionMapper;
        this.messageMapper = messageMapper;
        this.aiProvider = aiProvider;
        this.userMapper = userMapper;
        this.schoolMapper = schoolMapper;
        this.courseMapper = courseMapper;
        this.offeringMapper = offeringMapper;
        this.courseMemberMapper = courseMemberMapper;
        this.noteMapper = noteMapper;
        this.noteLikeMapper = noteLikeMapper;
        this.noteFavoriteMapper = noteFavoriteMapper;
        this.commentMapper = commentMapper;
        this.notificationMapper = notificationMapper;
        this.campusPostMapper = campusPostMapper;
        this.behaviorMapper = behaviorMapper;
        this.favoriteFolderMapper = favoriteFolderMapper;
        this.favoriteItemMapper = favoriteItemMapper;
        this.knowledgeContentMapper = knowledgeContentMapper;
        this.knowledgeService = knowledgeService;
        this.contentCache = contentCache;
        this.recordService = recordService;
    }

    @Override
    public List<ChatSessionDto> listSessions(Long userId) {
        requireLogin(userId);
        List<AiChatSession> rows = sessionMapper.selectList(new LambdaQueryWrapper<AiChatSession>()
                .eq(AiChatSession::getUserId, userId)
                .orderByDesc(AiChatSession::getUpdatedAt));
        List<ChatSessionDto> result = new ArrayList<>();
        for (AiChatSession s : rows) {
            result.add(toSessionDto(s));
        }
        return result;
    }

    @Override
    @Transactional
    public ChatSessionDto openSession(Long userId, String contextType, Long contextId, String title) {
        requireLogin(userId);
        String type = contextType == null || contextType.isBlank() ? "PERSONAL" : contextType.trim().toUpperCase();
        // 同类上下文复用会话（个人学习用 contextId=0 归一）
        Long ctxId = contextId == null ? 0L : contextId;
        AiChatSession existing = sessionMapper.selectOne(new LambdaQueryWrapper<AiChatSession>()
                .eq(AiChatSession::getUserId, userId)
                .eq(AiChatSession::getContextType, type)
                .eq(AiChatSession::getContextId, ctxId)
                .orderByDesc(AiChatSession::getUpdatedAt)
                .last("LIMIT 1"));
        if (existing != null) {
            return toSessionDto(existing);
        }
        AiChatSession s = new AiChatSession();
        s.setUserId(userId);
        s.setContextType(type);
        s.setContextId(ctxId);
        s.setTitle(title == null || title.isBlank() ? defaultTitle(type) : title.trim());
        s.setCreatedAt(LocalDateTime.now());
        s.setUpdatedAt(LocalDateTime.now());
        sessionMapper.insert(s);
        return toSessionDto(s);
    }

    @Override
    public List<ChatMessageDto> listMessages(Long userId, Long sessionId) {
        AiChatSession session = requireOwner(userId, sessionId);
        List<AiChatMessage> rows = messageMapper.selectList(new LambdaQueryWrapper<AiChatMessage>()
                .eq(AiChatMessage::getSessionId, session.getId())
                .orderByAsc(AiChatMessage::getCreatedAt)
                .orderByAsc(AiChatMessage::getId));
        List<ChatMessageDto> result = new ArrayList<>();
        for (AiChatMessage m : rows) {
            result.add(toMessageDto(m));
        }
        return result;
    }

    @Override
    @Transactional
    public ChatSendResponse send(Long userId, Long sessionId, String question) {
        AiChatSession session = requireOwner(userId, sessionId);
        if (question == null || question.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "问题不能为空");
        }
        String q = question.trim();

        // 历史消息：只取最近 20 条，控制上下文长度
        List<AiChatMessage> historyRows = messageMapper.selectList(new LambdaQueryWrapper<AiChatMessage>()
                .eq(AiChatMessage::getSessionId, session.getId())
                .orderByDesc(AiChatMessage::getCreatedAt)
                .last("LIMIT 20"));
        List<String[]> history = new ArrayList<>();
        // selectList 为倒序，反转成正序的 user/assistant 对
        List<AiChatMessage> asc = new ArrayList<>(historyRows);
        java.util.Collections.reverse(asc);
        for (int i = 0; i + 1 < asc.size(); i++) {
            AiChatMessage u = asc.get(i);
            AiChatMessage a = asc.get(i + 1);
            if (ROLE_USER.equals(u.getRole()) && ROLE_ASSISTANT.equals(a.getRole())) {
                history.add(new String[]{u.getContent(), a.getContent()});
                i++;
            }
        }

        String context = buildContext(userId, session);
        // 上下文仅取真实可读内容，笔记不存在/无权限/暂无公开笔记时返回 null；统一回退为空串，
        // 避免 StringBuilder(null) 触发 NullPointerException 导致前端「内部服务器错误」。
        String safeContext = context == null ? "" : context;
        // 内容指纹：上下文 + 问题 + 历史问答（同一内容命中即复用，避免重复请求 AI 消耗 token）
        StringBuilder fpRaw = new StringBuilder(safeContext).append('\n').append(q);
        for (String[] pair : history) {
            fpRaw.append('\n').append(pair[0]).append('\u0001').append(pair[1]);
        }
        String cacheKey = contentCache.fingerprint("AI_CHAT", fpRaw.toString());
        String answer = contentCache.get(cacheKey);
        if (answer == null) {
            answer = aiProvider.chat(context, history, q);
            if (answer != null) {
                contentCache.put("AI_CHAT", cacheKey, answer, aiProvider.modelName(), null);
            }
        }

        AiChatMessage userMsg = new AiChatMessage();
        userMsg.setSessionId(session.getId());
        userMsg.setRole(ROLE_USER);
        userMsg.setContent(q);
        userMsg.setCreatedAt(LocalDateTime.now());
        messageMapper.insert(userMsg);

        AiChatMessage aiMsg = new AiChatMessage();
        aiMsg.setSessionId(session.getId());
        aiMsg.setRole(ROLE_ASSISTANT);
        aiMsg.setContent(answer == null ? "" : answer);
        aiMsg.setCreatedAt(LocalDateTime.now().plusNanos(1));
        messageMapper.insert(aiMsg);

        // V9 留痕：问答成功后记录用户维度 AI 内容（失败静默，不影响主流程）
        try {
            String qTitle = q.length() > 40 ? q.substring(0, 40) + "…" : q + "…";
            recordService.record(userId, "AI_CHAT", qTitle, clip(answer, 80), aiProvider.modelName());
        } catch (Exception ignored) {
            // 记录失败不影响问答主流程
        }

        session.setUpdatedAt(LocalDateTime.now());
        sessionMapper.updateById(session);

        ChatSendResponse resp = new ChatSendResponse();
        resp.setSessionId(session.getId());
        resp.setUserContent(q);
        resp.setAnswer(answer);
        return resp;
    }

    @Override
    @Transactional
    public void deleteSession(Long userId, Long sessionId) {
        AiChatSession session = requireOwner(userId, sessionId);
        messageMapper.delete(new LambdaQueryWrapper<AiChatMessage>()
                .eq(AiChatMessage::getSessionId, session.getId()));
        sessionMapper.deleteById(session.getId());
    }

    /**
     * 深度融合上下文：按权限装配用户可见的真实数据（含笔记正文与操作记录）
     * （拥有者本人，或公开且审核通过），防止通过会话套取他人私有笔记内容。
     */
    private String buildContext(Long userId, AiChatSession session) {
        StringBuilder sb = new StringBuilder();
        int sections = 0;
        String type = session.getContextType() == null ? "PERSONAL" : session.getContextType().toUpperCase();

        // 1) 用户资料（只取本人可见的安全字段，绝不注入密码）
        SysUser user = userId == null ? null : userMapper.selectById(userId);
        if (user != null) {
            sections++;
            sb.append("【当前用户资料】\n");
            sb.append("- 用户名：").append(user.getUsername() == null ? "" : user.getUsername()).append("\n");
            sb.append("- 昵称：").append(user.getNickname() == null ? "" : user.getNickname()).append("\n");
            if (user.getCertRealName() != null && !user.getCertRealName().isBlank()) {
                sb.append("- 认证姓名：").append(user.getCertRealName()).append("\n");
            }
            if (user.getBio() != null && !user.getBio().isBlank()) {
                sb.append("- 个人简介：").append(user.getBio()).append("\n");
            }
            sb.append("- 认证状态：").append(user.getCertStatus() == null ? "未认证" : user.getCertStatus()).append("\n");
            Long schoolId = user.getCertSchoolId() != null ? user.getCertSchoolId() : user.getSchoolId();
            if (schoolId != null) {
                EduSchool school = schoolMapper.selectById(schoolId);
                if (school != null) {
                    sb.append("- 学校：").append(school.getSchoolName()).append("\n");
                }
            }
        }

        // 2) 用户加入的课程（课程名、教师、学期）
        if (userId != null) {
            List<EduCourseMember> members = courseMemberMapper.selectList(new LambdaQueryWrapper<EduCourseMember>()
                    .eq(EduCourseMember::getUserId, userId)
                    .eq(EduCourseMember::getStatus, 1)
                    .orderByDesc(EduCourseMember::getJoinedAt)
                    .last("LIMIT 10"));
            if (members != null && !members.isEmpty()) {
                List<Long> offeringIds = members.stream().map(EduCourseMember::getOfferingId)
                        .filter(java.util.Objects::nonNull).toList();
                if (!offeringIds.isEmpty()) {
                    List<EduCourseOffering> offerings = offeringMapper.selectBatchIds(offeringIds);
                    if (offerings != null && !offerings.isEmpty()) {
                        sections++;
                        sb.append("【我加入的课程】\n");
                        for (EduCourseOffering o : offerings) {
                            if (o == null) continue;
                            String courseName = "";
                            if (o.getCourseId() != null) {
                                EduCourse c = courseMapper.selectById(o.getCourseId());
                                if (c != null) courseName = c.getCourseName() == null ? "" : c.getCourseName();
                            }
                            sb.append("- ").append(courseName.isBlank() ? "(课程#" + o.getCourseId() + ")" : courseName)
                              .append("｜教师：").append(o.getTeacherName() == null ? "未知" : o.getTeacherName())
                              .append("｜学期：").append(o.getSemester() == null ? "-" : o.getSemester())
                              .append("\n");
                        }
                    }
                }
            }
        }

        // 3) 笔记正文：按上下文范围读取并拼接标题+内容，不只是一串编号
        List<EduNote> notes = new ArrayList<>();
        java.util.Map<Long, String> noteSources = new java.util.LinkedHashMap<>();
        if ("NOTE".equals(type) && session.getContextId() != null && session.getContextId() > 0) {
            EduNote single = noteMapper.selectById(session.getContextId());
            if (canReadNote(userId, single)) {
                notes.add(single);
            }
        } else if ("COURSE".equals(type) && session.getContextId() != null && session.getContextId() > 0) {
            List<EduNote> courseNotes = noteMapper.selectList(new LambdaQueryWrapper<EduNote>()
                    .eq(EduNote::getOfferingId, session.getContextId())
                    .eq(EduNote::getVisibility, "SHARED")
                    .eq(EduNote::getAuditStatus, "APPROVED")
                    .eq(EduNote::getDeleted, 0)
                    .orderByDesc(EduNote::getUpdatedAt)
                    .last("LIMIT 8"));
            if (courseNotes != null) notes.addAll(courseNotes);
        } else if (userId != null) {
            // 按「最近浏览 > 我的收藏 > 我的点赞 > 我发布的笔记」优先级注入，
            // 避免自己发布的笔记占满上限而把浏览/收藏的笔记正文挤掉。
            java.util.LinkedHashSet<Long> viewed = new java.util.LinkedHashSet<>();
            java.util.LinkedHashSet<Long> favorited = new java.util.LinkedHashSet<>();
            java.util.LinkedHashSet<Long> liked = new java.util.LinkedHashSet<>();
            addVisibleNoteIds(viewed, userId, behaviorMapper.selectList(new LambdaQueryWrapper<EduUserBehavior>()
                    .eq(EduUserBehavior::getUserId, userId)
                    .eq(EduUserBehavior::getTargetType, "NOTE")
                    .eq(EduUserBehavior::getBehaviorType, "VIEW")
                    .orderByDesc(EduUserBehavior::getCreatedAt).last("LIMIT 8")), false, false);
            addVisibleNoteIds(favorited, userId, noteFavoriteMapper.selectList(new LambdaQueryWrapper<EduNoteFavorite>()
                    .eq(EduNoteFavorite::getUserId, userId).orderByDesc(EduNoteFavorite::getCreatedAt).last("LIMIT 8")), false, true);
            addVisibleNoteIds(liked, userId, noteLikeMapper.selectList(new LambdaQueryWrapper<EduNoteLike>()
                    .eq(EduNoteLike::getUserId, userId).orderByDesc(EduNoteLike::getCreatedAt).last("LIMIT 8")), true, false);
            for (Long id : viewed) noteSources.put(id, "我最近浏览的笔记");
            for (Long id : favorited) noteSources.putIfAbsent(id, "我收藏的笔记");
            for (Long id : liked) noteSources.putIfAbsent(id, "我点赞的笔记");
            List<EduNote> mine = noteMapper.selectList(new LambdaQueryWrapper<EduNote>()
                    .eq(EduNote::getUserId, userId)
                    .eq(EduNote::getDeleted, 0)
                    .orderByDesc(EduNote::getUpdatedAt)
                    .last("LIMIT 8"));
            if (mine != null) {
                for (EduNote n : mine) {
                    if (canReadNote(userId, n)) noteSources.putIfAbsent(n.getId(), "我发布的笔记");
                }
            }
            for (Long id : noteSources.keySet()) {
                EduNote n = noteMapper.selectById(id);
                if (canReadNote(userId, n)) notes.add(n);
            }
        }
        if (!notes.isEmpty()) {
            sections++;
            sb.append("【笔记正文（用户可见范围，最近浏览/收藏优先）】\n");
            int limit = "NOTE".equals(type) ? 1 : 12;
            for (int i = 0; i < Math.min(notes.size(), limit); i++) {
                EduNote n = notes.get(i);
                String src = noteSources.get(n.getId());
                sb.append("---\n笔记 #").append(n.getId()).append("《")
                  .append(n.getTitle() == null ? "(无标题)" : n.getTitle()).append("》");
                if (src != null && !src.isBlank()) sb.append("｜来源：").append(src);
                if (n.getTopics() != null && !n.getTopics().isEmpty()) {
                    sb.append(" 标签：").append(String.join("、", n.getTopics()));
                }
                sb.append("\n");
                String content = safeNoteContent(n.getContent(), 1000);
                if (!content.isEmpty()) sb.append(content).append("\n");
            }
        }

        // 4) 我的行为与掌握状态（把编号解析成真实的笔记标题与内容摘要）
        if (userId != null) {
            List<EduUserBehavior> behaviors = behaviorMapper.selectList(new LambdaQueryWrapper<EduUserBehavior>()
                    .eq(EduUserBehavior::getUserId, userId)
                    .orderByDesc(EduUserBehavior::getCreatedAt)
                    .last("LIMIT 12"));
            if (behaviors != null && !behaviors.isEmpty()) {
                sections++;
                sb.append("【我的操作记录】\n");
                for (EduUserBehavior b : behaviors) {
                    sb.append("- ").append(b.getBehaviorType()).append(" ").append(describeTarget(userId, b.getTargetType(), b.getTargetId())).append("\n");
                }
            }
            List<EduNoteFavorite> favs = noteFavoriteMapper.selectList(new LambdaQueryWrapper<EduNoteFavorite>()
                    .eq(EduNoteFavorite::getUserId, userId)
                    .orderByDesc(EduNoteFavorite::getCreatedAt)
                    .last("LIMIT 8"));
            if (favs != null && !favs.isEmpty()) {
                sections++;
                sb.append("【我的收藏与掌握状态】\n");
                for (EduNoteFavorite f : favs) {
                    sb.append("- 笔记 ").append(describeTarget(userId, "NOTE", f.getNoteId()))
                      .append("｜掌握状态：").append(f.getMasteredStatus() == null ? "未标记" : f.getMasteredStatus()).append("\n");
                }
            }
            List<EduKnowledgeFavorite> folders = favoriteFolderMapper.selectList(new LambdaQueryWrapper<EduKnowledgeFavorite>()
                    .eq(EduKnowledgeFavorite::getUserId, userId)
                    .select(EduKnowledgeFavorite::getId));
            if (folders != null && !folders.isEmpty()) {
                List<Long> folderIds = folders.stream().map(EduKnowledgeFavorite::getId)
                        .filter(java.util.Objects::nonNull).toList();
                List<EduFavoriteItem> items = folderIds.isEmpty() ? List.of() : favoriteItemMapper.selectList(
                        new LambdaQueryWrapper<EduFavoriteItem>().in(EduFavoriteItem::getFavoriteId, folderIds).last("LIMIT 8"));
                if (items != null && !items.isEmpty()) {
                    sections++;
                    sb.append("【我的收藏夹条目】\n");
                    for (EduFavoriteItem it : items) {
                        sb.append("- ").append(it.getTitle() == null ? "(无标题条目)" : it.getTitle()).append("\n");
                    }
                }
            }
        }

        // 5) 我的评论与校园圈动态
        if (userId != null) {
            List<EduNoteComment> comments = commentMapper.selectList(new LambdaQueryWrapper<EduNoteComment>()
                    .eq(EduNoteComment::getUserId, userId)
                    .eq(EduNoteComment::getDeleted, 0)
                    .orderByDesc(EduNoteComment::getCreatedAt)
                    .last("LIMIT 6"));
            if (comments != null && !comments.isEmpty()) {
                sections++;
                sb.append("【我发表的评论】\n");
                for (EduNoteComment c : comments) {
                    sb.append("- 在笔记 ").append(describeTarget(userId, "NOTE", c.getNoteId()))
                      .append("：").append(c.getContent() == null ? "" : clip(c.getContent(), 160)).append("\n");
                }
            }
            List<CampusPost> posts = campusPostMapper.selectList(new LambdaQueryWrapper<CampusPost>()
                    .eq(CampusPost::getUserId, userId)
                    .orderByDesc(CampusPost::getCreatedAt)
                    .last("LIMIT 6"));
            if (posts != null && !posts.isEmpty()) {
                sections++;
                sb.append("【我发布的校园圈帖子】\n");
                for (CampusPost p : posts) {
                    if ("REJECTED".equalsIgnoreCase(p.getAuditStatus())) continue;
                    sb.append("- ").append(p.getTitle() == null ? "" : p.getTitle() + "：")
                      .append(clip(p.getContent(), 200)).append("\n");
                }
            }
        }

        // 6) 用户可见的校园圈动态（审核通过，本校或全校园可见）
        Long viewerSchool = user == null ? null : (user.getCertSchoolId() != null ? user.getCertSchoolId() : user.getSchoolId());
        LambdaQueryWrapper<CampusPost> postQuery = new LambdaQueryWrapper<CampusPost>()
                .eq(CampusPost::getAuditStatus, "APPROVED")
                .orderByDesc(CampusPost::getCreatedAt)
                .last("LIMIT 6");
        if (viewerSchool == null) {
            postQuery.eq(CampusPost::getVisibility, "ALL");
        } else {
            postQuery.and(w -> w.eq(CampusPost::getVisibility, "ALL").or().eq(CampusPost::getSchoolId, viewerSchool));
        }
        List<CampusPost> visiblePosts = campusPostMapper.selectList(postQuery);
        if (visiblePosts != null && !visiblePosts.isEmpty()) {
            sections++;
            sb.append("【校园圈可见动态】\n");
            for (CampusPost p : visiblePosts) {
                sb.append("- ").append(p.getTitle() == null ? "" : p.getTitle() + "：")
                  .append(p.getContent() == null ? "" : clip(p.getContent(), 180)).append("\n");
            }
        }

        // 7) 站内消息（用户可见的评论/发布提醒）
        if (userId != null) {
            List<EduNotification> notifs = notificationMapper.selectList(new LambdaQueryWrapper<EduNotification>()
                    .eq(EduNotification::getUserId, userId)
                    .orderByDesc(EduNotification::getCreatedAt)
                    .last("LIMIT 6"));
            if (notifs != null && !notifs.isEmpty()) {
                sections++;
                sb.append("【我的站内消息】\n");
                for (EduNotification n : notifs) {
                    sb.append("- ").append(n.getType() == null ? "消息" : n.getType())
                      .append(" 笔记 ").append(describeTarget(userId, "NOTE", n.getNoteId()))
                      .append(n.getCommentContent() == null ? "" : "：" + clip(n.getCommentContent(), 120))
                      .append("\n");
                }
            }
        }

        // 8) 知识库内容（标题 + 正文片段）
        try {
            List<EduKnowledgeContent> knowledge = knowledgeContentMapper.selectList(new LambdaQueryWrapper<EduKnowledgeContent>()
                    .eq(EduKnowledgeContent::getStatus, "ACTIVE")
                    .orderByDesc(EduKnowledgeContent::getUpdatedAt)
                    .last("LIMIT 6"));
            if (knowledge != null && !knowledge.isEmpty()) {
                sections++;
                sb.append("【知识库内容】\n");
                for (EduKnowledgeContent c : knowledge) {
                    sb.append("- ").append(c.getTitle() == null ? "(无标题)" : c.getTitle())
                      .append("：").append(c.getContent() == null ? "" : clip(c.getContent(), 300)).append("\n");
                }
            }
        } catch (Exception ignored) {
            // 知识库表暂不可用时，不影响其它上下文
        }

        return sections == 0 ? null : sb.toString();
    }

    private boolean canReadNote(Long userId, EduNote note) {
        if (note == null || Integer.valueOf(1).equals(note.getDeleted())) return false;
        boolean owner = userId != null && userId.equals(note.getUserId());
        boolean publicApproved = "SHARED".equalsIgnoreCase(note.getVisibility())
                && "APPROVED".equalsIgnoreCase(note.getAuditStatus());
        return owner || publicApproved;
    }

    private void addVisibleNoteIds(java.util.Set<Long> target, Long userId, List<?> rows, boolean useLikeId, boolean useFavoriteId) {
        if (rows == null || userId == null) return;
        for (Object row : rows) {
            Long noteId = null;
            if (useLikeId && row instanceof EduNoteLike) noteId = ((EduNoteLike) row).getNoteId();
            else if (useFavoriteId && row instanceof EduNoteFavorite) noteId = ((EduNoteFavorite) row).getNoteId();
            else if (row instanceof EduUserBehavior) noteId = ((EduUserBehavior) row).getTargetId();
            if (noteId == null) continue;
            EduNote n = noteMapper.selectById(noteId);
            if (canReadNote(userId, n)) target.add(noteId);
        }
    }

    private String describeTarget(Long userId, String targetType, Long targetId) {
        if (targetId == null) return "(未知对象)";
        if ("NOTE".equalsIgnoreCase(targetType)) {
            EduNote n = noteMapper.selectById(targetId);
            if (canReadNote(userId, n)) {
                String title = n.getTitle() == null ? "(无标题)" : n.getTitle();
                String snippet = safeNoteContent(n.getContent(), 60);
                return "《" + title + "》" + (snippet.isEmpty() ? "" : "（" + snippet + "）");
            }
            return "(笔记#" + targetId + ")";
        }
        if ("COURSE".equalsIgnoreCase(targetType)) {
            EduCourseOffering o = offeringMapper.selectById(targetId);
            if (o != null) {
                EduCourse c = o.getCourseId() == null ? null : courseMapper.selectById(o.getCourseId());
                return "课程《" + (c == null || c.getCourseName() == null ? "(未知课程)" : c.getCourseName())
                        + "》" + (o.getTeacherName() == null ? "" : "（教师：" + o.getTeacherName() + "）");
            }
            return "(课程#" + targetId + ")";
        }
        return targetType + "#" + targetId;
    }

    private static String safeNoteContent(String raw, int max) {
        if (raw == null || raw.isBlank()) return "";
        String text = raw.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        int marker = text.indexOf("<!--EDS_ATTACH:");
        if (marker >= 0) text = text.substring(0, marker).trim();
        return text.length() > max ? text.substring(0, max) + "…" : text;
    }



    private AiChatSession requireOwner(Long userId, Long sessionId) {
        requireLogin(userId);
        if (sessionId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "会话 ID 不能为空");
        }
        AiChatSession s = sessionMapper.selectById(sessionId);
        if (s == null || !userId.equals(s.getUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权访问该会话");
        }
        return s;
    }

    private void requireLogin(Long userId) {
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
    }

    private String defaultTitle(String type) {
        switch (type) {
            case "NOTE": return "笔记问答";
            case "KNOWLEDGE": return "知识点问答";
            case "COURSE": return "课程问答";
            default: return "学习问答";
        }
    }

    private ChatSessionDto toSessionDto(AiChatSession s) {
        ChatSessionDto dto = new ChatSessionDto();
        dto.setId(s.getId());
        dto.setContextType(s.getContextType());
        dto.setContextId(s.getContextId());
        dto.setTitle(s.getTitle());
        dto.setUpdatedAt(s.getUpdatedAt() == null ? null : s.getUpdatedAt().format(FMT));
        return dto;
    }

    private ChatMessageDto toMessageDto(AiChatMessage m) {
        ChatMessageDto dto = new ChatMessageDto();
        dto.setId(m.getId());
        dto.setRole(m.getRole());
        dto.setContent(m.getContent());
        dto.setCreatedAt(m.getCreatedAt() == null ? null : m.getCreatedAt().format(FMT));
        return dto;
    }

    /** 摘要截取，null 原样返回 */
    private static String clip(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() > max ? text.substring(0, max) : text;
    }
}
