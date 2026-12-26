package com.edushare.notification.service;

import com.edushare.notification.dto.NotificationResponse;
import com.edushare.notification.dto.WatchedNoteDto;

import java.util.List;

/** 站内通知业务契约：插眼评论订阅 + 关注用户发布提醒 */
public interface NotificationService {
    /** 插眼笔记（幂等） */
    void watch(Long userId, Long noteId);
    /** 取消插眼 */
    void unwatch(Long userId, Long noteId);
    /** 查询当前用户是否插眼该笔记 */
    boolean isWatching(Long userId, Long noteId);
    /** 新评论事件：给该笔记的所有插眼者生成未读提醒（排除评论者自己） */
    void onNewComment(Long actorId, Long noteId, Long commentId, String content);
    /** 笔记发布事件：给关注发布者的所有用户生成未读提醒（排除发布者自己） */
    void onNotePublished(Long actorId, Long noteId);
    /** 审核结果事件：给内容作者生成站内信+推送（APPROVED 通过 / REJECTED 驳回） */
    void onReviewResult(Long authorId, Long bizId, String title, String decision, String reason);
    /** 学校认证状态通知：PENDING 正在审核 / CERTIFIED 认证成功 / REJECTED 认证驳回 */
    void onCertificationResult(Long userId, String status, String reason);
    /** 单端在线挤下线通知（SYSTEM）：含账户名、时间、登录 IP 与被踢原因 */
    void onKickedOut(Long userId, String username, String platform, String ip, String kickTime,
                     String reason, String oldSessionId);
    /** 头像 AI 审核结果通知（AUDIT） */
    void onAvatarReviewResult(Long userId, String decision, String reason);
    /** 当前用户的消息列表（按时间倒序，含昵称/笔记标题） */
    List<NotificationResponse> listMine(Long userId, int limit);
    /** 当前用户未读消息数 */
    long unreadCount(Long userId);
    /** 标记单条消息已读（仅本人） */
    void markRead(Long userId, Long notificationId);
    /** 全部标为已读 */
    void markAllRead(Long userId);
    /** 当前用户插眼（订阅）的笔记列表，按插眼时间倒序 */
    List<WatchedNoteDto> listWatched(Long userId);
}
