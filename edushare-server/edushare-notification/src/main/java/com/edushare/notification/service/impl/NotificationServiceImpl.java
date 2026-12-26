package com.edushare.notification.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.notification.dto.NotificationPushEvent;
import com.edushare.notification.dto.NotificationResponse;
import com.edushare.notification.dto.WatchedNoteDto;
import com.edushare.notification.entity.EduNoteWatch;
import com.edushare.notification.entity.EduNotification;
import com.edushare.notification.mapper.EduNoteWatchMapper;
import com.edushare.notification.mapper.EduNotificationMapper;
import com.edushare.notification.push.NotificationPushSender;
import com.edushare.notification.service.NotificationService;
import com.edushare.note.entity.EduNote;
import com.edushare.note.entity.EduNoteLike;
import com.edushare.note.mapper.EduNoteMapper;
import com.edushare.note.mapper.EduNoteLikeMapper;
import com.edushare.system.entity.EduUserFollow;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.EduUserFollowMapper;
import com.edushare.system.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 站内通知实现：插眼评论提醒 + 关注用户发布提醒 */
@Service
public class NotificationServiceImpl implements NotificationService {

    private static final String TYPE_COMMENT = "COMMENT";
    private static final String TYPE_PUBLISH = "PUBLISH";
    private static final String TYPE_AUDIT = "AUDIT";
    private static final String TYPE_SYSTEM = "SYSTEM";

    private final EduNoteWatchMapper watchMapper;
    private final EduNotificationMapper notificationMapper;
    private final EduNoteMapper noteMapper;
    private final EduNoteLikeMapper likeMapper;
    private final SysUserMapper userMapper;
    private final EduUserFollowMapper followMapper;
    private final NotificationPushSender pushSender;

    public NotificationServiceImpl(EduNoteWatchMapper watchMapper,
                                   EduNotificationMapper notificationMapper,
                                   EduNoteMapper noteMapper,
                                   EduNoteLikeMapper likeMapper,
                                   SysUserMapper userMapper,
                                   EduUserFollowMapper followMapper,
                                   NotificationPushSender pushSender) {
        this.watchMapper = watchMapper;
        this.notificationMapper = notificationMapper;
        this.noteMapper = noteMapper;
        this.likeMapper = likeMapper;
        this.userMapper = userMapper;
        this.followMapper = followMapper;
        this.pushSender = pushSender;
    }

    @Override
    @Transactional
    public void watch(Long userId, Long noteId) {
        requireLogin(userId);
        requireNote(noteId);
        Long exists = watchMapper.selectCount(new LambdaQueryWrapper<EduNoteWatch>()
                .eq(EduNoteWatch::getUserId, userId)
                .eq(EduNoteWatch::getNoteId, noteId));
        if (exists != null && exists > 0) {
            return; // 幂等
        }
        EduNoteWatch watch = new EduNoteWatch();
        watch.setUserId(userId);
        watch.setNoteId(noteId);
        watch.setCreatedAt(LocalDateTime.now());
        watchMapper.insert(watch);
    }

    @Override
    @Transactional
    public void unwatch(Long userId, Long noteId) {
        requireLogin(userId);
        watchMapper.delete(new LambdaQueryWrapper<EduNoteWatch>()
                .eq(EduNoteWatch::getUserId, userId)
                .eq(EduNoteWatch::getNoteId, noteId));
    }

    @Override
    public boolean isWatching(Long userId, Long noteId) {
        if (userId == null) {
            return false;
        }
        Long count = watchMapper.selectCount(new LambdaQueryWrapper<EduNoteWatch>()
                .eq(EduNoteWatch::getUserId, userId)
                .eq(EduNoteWatch::getNoteId, noteId));
        return count != null && count > 0;
    }

    @Override
    @Transactional
    public void onNewComment(Long actorId, Long noteId, Long commentId, String content) {
        // 给所有插眼者生成提醒，排除评论者自己
        List<EduNoteWatch> watchers = watchMapper.selectList(new LambdaQueryWrapper<EduNoteWatch>()
                .eq(EduNoteWatch::getNoteId, noteId));
        if (watchers == null || watchers.isEmpty()) {
            return;
        }
        String brief = content == null ? "" : (content.length() > 100 ? content.substring(0, 100) : content);
        EduNote commentNote = noteMapper.selectById(noteId);
        String commentNoteTitle = commentNote == null ? null : commentNote.getTitle();
        String commentActorName = resolveActorName(actorId);
        for (EduNoteWatch watch : watchers) {
            if (Objects.equals(watch.getUserId(), actorId)) {
                continue;
            }
            EduNotification notification = new EduNotification();
            notification.setUserId(watch.getUserId());
            notification.setNoteId(noteId);
            notification.setCommentId(commentId);
            notification.setActorId(actorId);
            notification.setCommentContent(brief);
            notification.setType(TYPE_COMMENT);
            notification.setIsRead(0);
            notification.setCreatedAt(LocalDateTime.now());
            notificationMapper.insert(notification);
            // 事务提交后再推送，保证客户端收到提醒时消息本体已落库
            final Long receiverId = watch.getUserId();
            final NotificationPushEvent pushEvent = buildPushEvent(notification, brief,
                    commentActorName, commentNoteTitle);
            afterCommit(() -> pushSender.push(receiverId, pushEvent));
        }
    }

    @Override
    @Transactional
    public void onNotePublished(Long actorId, Long noteId) {
        if (actorId == null || noteId == null) {
            return;
        }
        // 给所有关注了发布者的用户生成提醒：关注关系为 (userId=关注者, targetUserId=被关注者=发布者)
        List<EduUserFollow> followers = followMapper.selectList(new LambdaQueryWrapper<EduUserFollow>()
                .eq(EduUserFollow::getTargetUserId, actorId));
        if (followers == null || followers.isEmpty()) {
            return;
        }
        for (EduUserFollow follow : followers) {
            Long followerId = follow.getUserId();
            if (Objects.equals(followerId, actorId)) {
                continue;
            }
            EduNotification notification = new EduNotification();
            notification.setUserId(followerId);
            notification.setNoteId(noteId);
            notification.setActorId(actorId);
            notification.setType(TYPE_PUBLISH);
            notification.setIsRead(0);
            notification.setCreatedAt(LocalDateTime.now());
            notificationMapper.insert(notification);
            // 事务提交后再推送
            final Long receiverId = followerId;
            final String actorName = resolveActorName(actorId);
            final EduNote publishedNote = noteMapper.selectById(noteId);
            final NotificationPushEvent pushEvent = buildPushEvent(notification,
                    "发布了新笔记", actorName, publishedNote == null ? null : publishedNote.getTitle());
            afterCommit(() -> pushSender.push(receiverId, pushEvent));
        }
    }

    @Override
    @Transactional
    public void onReviewResult(Long authorId, Long bizId, String title, String decision, String reason) {
        if (authorId == null || bizId == null || decision == null) {
            return;
        }
        String brief;
        if ("PENDING".equals(decision)) {
            brief = "已提交审核，通过后会通知你";
        } else {
            boolean approved = "APPROVED".equals(decision);
            brief = (approved ? "审核通过，内容已公开" : "审核未通过")
                    + (reason == null || reason.isBlank() ? "" : "：" + reason);
        }
        if (brief.length() > 100) {
            brief = brief.substring(0, 100);
        }
        EduNotification notification = new EduNotification();
        notification.setUserId(authorId);
        notification.setNoteId(bizId);
        notification.setActorId(null);
        notification.setCommentContent(brief);
        notification.setType(TYPE_AUDIT);
        notification.setIsRead(0);
        notification.setCreatedAt(LocalDateTime.now());
        notificationMapper.insert(notification);
        final NotificationPushEvent pushEvent = buildPushEvent(notification, brief, "智学汇", title);
        pushEvent.setType(TYPE_AUDIT);
        afterCommit(() -> pushSender.push(authorId, pushEvent));
    }

    @Override
    @Transactional
    public void onCertificationResult(Long userId, String status, String reason) {
        if (userId == null || status == null) return;
        String brief;
        if ("PENDING".equals(status)) {
            brief = "学校认证材料已收到，正在人工审核中，请耐心等待";
        } else if ("CERTIFIED".equals(status)) {
            brief = "学校认证成功，已解锁校园圈与公开知识库权限";
        } else if ("REJECTED".equals(status)) {
            brief = "学校认证未通过" + (reason == null || reason.isBlank() ? "，请重新提交学信网学籍在线验证报告" : "：" + reason);
        } else {
            return;
        }
        EduNotification notification = new EduNotification();
        notification.setUserId(userId);
        notification.setActorId(null);
        notification.setCommentContent(brief);
        notification.setType(TYPE_AUDIT);
        notification.setIsRead(0);
        notification.setCreatedAt(LocalDateTime.now());
        notificationMapper.insert(notification);
        final NotificationPushEvent pushEvent = buildPushEvent(notification, brief, "智学汇", "学校认证");
        pushEvent.setType(TYPE_AUDIT);
        afterCommit(() -> pushSender.push(userId, pushEvent));
    }

    @Override
    @Transactional
    public void onKickedOut(Long userId, String username, String platform, String ip, String kickTime,
                            String reason, String oldSessionId) {
        if (userId == null) return;
        String brief = "账号：" + (username == null || username.isBlank() ? "未知" : username)
                + "；时间：" + (kickTime == null || kickTime.isBlank() ? LocalDateTime.now(ZoneId.of("Asia/Shanghai")).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : kickTime)
                + "；登录 IP：" + (ip == null || ip.isBlank() ? "未知" : ip)
                + "；原因：" + (reason == null || reason.isBlank() ? "账号已在其他设备登录" : reason)
                + "。当前设备已下线，请点击确定退出。";
        EduNotification notification = new EduNotification();
        notification.setUserId(userId);
        notification.setActorId(null);
        notification.setCommentContent(brief);
        notification.setType(TYPE_SYSTEM);
        notification.setIsRead(0);
        notification.setCreatedAt(LocalDateTime.now());
        notificationMapper.insert(notification);
        final NotificationPushEvent pushEvent = buildPushEvent(notification, brief, "智学汇", "账号安全");
        pushEvent.setType("KICK_OUT");
        pushEvent.setAccountName(username);
        pushEvent.setLoginIp(ip);
        pushEvent.setLoginTime(kickTime);
        pushEvent.setKickReason(reason);
        pushEvent.setTargetSessionId(oldSessionId);
        afterCommit(() -> pushSender.push(userId, pushEvent));
    }

    @Override
    @Transactional
    public void onAvatarReviewResult(Long userId, String decision, String reason) {
        if (userId == null || decision == null) return;
        String brief;
        if ("PENDING".equals(decision)) {
            brief = "头像已提交 AI 审核，通过后会通知你";
        } else if ("APPROVED".equals(decision)) {
            brief = "头像 AI 审核通过，已更新头像";
        } else if ("REJECTED".equals(decision)) {
            brief = "头像 AI 审核未通过" + (reason == null || reason.isBlank() ? "，请更换图片后重试" : "：" + reason);
        } else {
            return;
        }
        if (brief.length() > 100) brief = brief.substring(0, 100);
        EduNotification notification = new EduNotification();
        notification.setUserId(userId);
        notification.setActorId(null);
        notification.setCommentContent(brief);
        notification.setType(TYPE_AUDIT);
        notification.setIsRead(0);
        notification.setCreatedAt(LocalDateTime.now());
        notificationMapper.insert(notification);
        final NotificationPushEvent pushEvent = buildPushEvent(notification, brief, "智学汇", "头像审核");
        pushEvent.setType(TYPE_AUDIT);
        afterCommit(() -> pushSender.push(userId, pushEvent));
    }

    @Override
    public List<NotificationResponse> listMine(Long userId, int limit) {
        requireLogin(userId);
        int size = limit <= 0 ? 50 : Math.min(limit, 200);
        List<EduNotification> rows = notificationMapper.selectList(new LambdaQueryWrapper<EduNotification>()
                .eq(EduNotification::getUserId, userId)
                .orderByDesc(EduNotification::getCreatedAt)
                .last("LIMIT " + size));
        List<NotificationResponse> result = new ArrayList<>();
        if (rows == null || rows.isEmpty()) {
            return result;
        }
        // 批量取昵称与笔记标题，先去重再 selectBatchIds，避免逐条查询的 N+1
        Set<Long> actorIds = rows.stream().map(EduNotification::getActorId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> noteIds = rows.stream().map(EduNotification::getNoteId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, SysUser> users = new HashMap<>();
        if (!actorIds.isEmpty()) {
            for (SysUser user : userMapper.selectBatchIds(actorIds)) {
                users.put(user.getId(), user);
            }
        }
        Map<Long, EduNote> notes = new HashMap<>();
        if (!noteIds.isEmpty()) {
            for (EduNote note : noteMapper.selectBatchIds(noteIds)) {
                notes.put(note.getId(), note);
            }
        }
        Map<Long, String> userNames = new HashMap<>();
        Map<Long, String> noteTitles = new HashMap<>();
        for (Long actorId : actorIds) {
            SysUser user = users.get(actorId);
            userNames.put(actorId, user == null
                    ? ("用户" + actorId)
                    : (user.getNickname() != null && !user.getNickname().isBlank()
                        ? user.getNickname() : user.getUsername()));
        }
        for (Long noteId : noteIds) {
            EduNote note = notes.get(noteId);
            noteTitles.put(noteId, note == null ? "笔记" : note.getTitle());
        }
        for (EduNotification row : rows) {
            NotificationResponse resp = new NotificationResponse();
            resp.setId(row.getId());
            resp.setNoteId(row.getNoteId());
            resp.setNoteTitle(noteTitles.get(row.getNoteId()));
            resp.setActorId(row.getActorId());
            resp.setActorName(userNames.get(row.getActorId()));
            resp.setCommentContent(row.getCommentContent());
            resp.setType(row.getType());
            resp.setRead(row.getIsRead() != null && row.getIsRead() == 1);
            resp.setCreatedAt(row.getCreatedAt());
            result.add(resp);
        }
        return result;
    }

    @Override
    public long unreadCount(Long userId) {
        if (userId == null) {
            return 0L;
        }
        // 与 listMine 口径一致：is_read 为 NULL 或 0 均视为未读，避免列表有红点但未读数为 0
        Long count = notificationMapper.selectCount(new LambdaQueryWrapper<EduNotification>()
                .eq(EduNotification::getUserId, userId)
                .and(w -> w.isNull(EduNotification::getIsRead).or().eq(EduNotification::getIsRead, 0)));
        return count == null ? 0L : count;
    }

    @Override
    @Transactional
    public void markRead(Long userId, Long notificationId) {
        requireLogin(userId);
        EduNotification row = notificationMapper.selectById(notificationId);
        if (row == null || !Objects.equals(userId, row.getUserId())) {
            throw new BizException(ErrorCode.NOTE_NO_PERMISSION, "无权操作该消息");
        }
        row.setIsRead(1);
        notificationMapper.update(row, new LambdaQueryWrapper<EduNotification>()
                .eq(EduNotification::getId, notificationId)
                .eq(EduNotification::getUserId, userId));
    }

    @Override
    @Transactional
    public void markAllRead(Long userId) {
        requireLogin(userId);
        // 单条批量 UPDATE 替代逐条 updateById，避免 N+1 次数据库往返
        EduNotification patch = new EduNotification();
        patch.setIsRead(1);
        notificationMapper.update(patch, new LambdaQueryWrapper<EduNotification>()
                .eq(EduNotification::getUserId, userId)
                .and(w -> w.isNull(EduNotification::getIsRead).or().eq(EduNotification::getIsRead, 0)));
    }

    @Override
    public List<WatchedNoteDto> listWatched(Long userId) {
        List<WatchedNoteDto> result = new ArrayList<>();
        if (userId == null) {
            return result;
        }
        List<EduNoteWatch> watches = watchMapper.selectList(new LambdaQueryWrapper<EduNoteWatch>()
                .eq(EduNoteWatch::getUserId, userId)
                .orderByDesc(EduNoteWatch::getCreatedAt));
        if (watches == null || watches.isEmpty()) {
            return result;
        }
        // 批量收集有效笔记，避免逐条查询与 N+1
        List<EduNote> notes = new ArrayList<>();
        for (EduNoteWatch watch : watches) {
            EduNote note = noteMapper.selectById(watch.getNoteId());
            if (note != null && (note.getDeleted() == null || note.getDeleted() != 1)) {
                notes.add(note);
            }
        }
        if (notes.isEmpty()) {
            return result;
        }
        List<Long> noteIds = notes.stream().map(EduNote::getId).filter(Objects::nonNull).collect(java.util.stream.Collectors.toList());
        // 当前用户已点赞集合
        java.util.Set<Long> likedIds = new java.util.HashSet<>();
        for (EduNoteLike like : likeMapper.selectList(new LambdaQueryWrapper<EduNoteLike>()
                .eq(EduNoteLike::getUserId, userId).in(EduNoteLike::getNoteId, noteIds))) {
            likedIds.add(like.getNoteId());
        }
        // 点赞总数：一次 group by 查询，避免逐条 count（N+1）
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
        // 作者头像/昵称：批量查，避免 N+1
        java.util.Set<Long> authorIds = notes.stream().map(EduNote::getUserId)
                .filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
        Map<Long, SysUser> authors = new HashMap<>();
        if (!authorIds.isEmpty()) {
            for (SysUser u : userMapper.selectList(new LambdaQueryWrapper<SysUser>().in(SysUser::getId, authorIds))) {
                authors.put(u.getId(), u);
            }
        }
        for (EduNote note : notes) {
            WatchedNoteDto dto = new WatchedNoteDto();
            dto.setId(note.getId());
            dto.setOfferingId(note.getOfferingId());
            dto.setUserId(note.getUserId());
            dto.setTitle(note.getTitle());
            dto.setContent(note.getContent());
            dto.setVisibility(note.getVisibility());
            dto.setAuditStatus(note.getAuditStatus());
            dto.setKnowledgeStatus(note.getKnowledgeStatus());
            dto.setCurrentVersion(note.getCurrentVersion());
            dto.setTopics(note.getTopics());
            dto.setLiked(likedIds.contains(note.getId()));
            Long cnt = likeCounts.get(note.getId());
            dto.setLikeCount(cnt == null ? 0L : cnt);
            // 作者头像/昵称（批量查询结果）
            SysUser author = note.getUserId() == null ? null : authors.get(note.getUserId());
            if (author != null) {
                dto.setAuthorAvatar(author.getAvatar());
                dto.setAuthorNickname(author.getNickname() != null && !author.getNickname().isBlank()
                        ? author.getNickname() : author.getUsername());
            }
            result.add(dto);
        }
        return result;
    }

    /** 组装 SSE 推送载荷；昵称按 actorId 批量缓存外的一次兜底查询（仅推送路径，非列表主链路） */
    private NotificationPushEvent buildPushEvent(EduNotification row, String commentContent,
                                                 String actorName, String noteTitle) {
        NotificationPushEvent event = new NotificationPushEvent();
        event.setNotificationId(row.getId());
        event.setNoteId(row.getNoteId());
        event.setCommentContent(commentContent);
        event.setActorId(row.getActorId());
        event.setActorName(actorName);
        event.setNoteTitle(noteTitle);
        event.setType(row.getType());
        event.setCreatedAt(row.getCreatedAt() == null ? null : row.getCreatedAt().toString());
        return event;
    }

    /** 解析操作者昵称：nickname 优先，否则 username */
    private String resolveActorName(Long actorId) {
        if (actorId == null) {
            return "用户";
        }
        SysUser user = userMapper.selectById(actorId);
        if (user == null) {
            return "用户" + actorId;
        }
        return user.getNickname() != null && !user.getNickname().isBlank()
                ? user.getNickname() : user.getUsername();
    }

    /** 有事务时提交后执行，无事务时立即执行（推送失败不影响通知入库） */
    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    safeRun(action);
                }
            });
        } else {
            safeRun(action);
        }
    }

    private void safeRun(Runnable action) {
        try {
            action.run();
        } catch (Exception ignored) {
            // 实时推送失败不影响消息本体（已在 MySQL）
        }
    }

    private void requireLogin(Long userId) {
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
    }

    private void requireNote(Long noteId) {
        EduNote note = noteMapper.selectById(noteId);
        if (note == null) {
            throw new BizException(ErrorCode.NOTE_NOT_FOUND, "笔记不存在");
        }
    }
}
