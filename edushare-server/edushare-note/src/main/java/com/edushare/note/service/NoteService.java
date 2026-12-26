package com.edushare.note.service;

import com.edushare.common.page.PageResult;
import com.edushare.note.dto.*;
import com.edushare.note.entity.EduNote;
import com.edushare.note.entity.EduNoteComment;
import java.util.List;

/** 笔记与互动业务契约（FR-019~FR-028） */
public interface NoteService {
    /** FR-019/FR-022 创建笔记；share=false 保持私有 */
    EduNote createNote(Long userId, NoteCreateRequest request);
    /** 笔记详情，需校验私有笔记仅拥有者可访问（FR-005/AC-011） */
    EduNote getNote(Long userId, Long noteId);

    /** 记录一次笔记浏览（仅供详情接口调用，避免内部校验重复计数） */
    void recordView(Long userId, Long noteId);
    /** FR-021 修改笔记（校验编辑权限，产生新版本 FR-027） */
    EduNote updateNote(Long userId, Long noteId, NoteUpdateRequest request);
    /** 删除本人笔记；已入库需按不同处置逻辑（FR-022 注释） */
    void deleteNote(Long userId, Long noteId);
    /** FR-022 主动分享到课程空间，进入审核流程 */
    void shareNote(Long userId, Long noteId);
    /** FR-023 收藏 */
    void favorite(Long userId, Long noteId);
    /** 取消收藏 */
    void unfavorite(Long userId, Long noteId);
    /** 设置收藏笔记的掌握状态：NONE / MASTERED / UNMASTERED（须已收藏） */
    void setMasteredStatus(Long userId, Long noteId, String status);
    /** 查询当前用户对某笔记的收藏与掌握状态 */
    com.edushare.note.dto.FavoriteStatusResponse favoriteStatus(Long userId, Long noteId);
    /** FR-024 点赞/取消点赞 */
    void like(Long userId, Long noteId, boolean like);
    /** FR-025 发表评论 */
    EduNoteComment addComment(Long userId, Long noteId, CommentRequest request);
    /** FR-025 评论列表（需校验笔记可见性，私有笔记仅拥有者可读） */
    List<EduNoteComment> listComments(Long userId, Long noteId);
    /** 删除评论：评论作者本人或笔记作者（可清理本笔记下评论） */
    void deleteComment(Long userId, Long noteId, Long commentId);
    /** FR-026 搜索笔记：自己的笔记 + 他人审核通过的共享笔记 */
    PageResult<EduNote> search(Long userId, NoteQueryRequest request);
    /** 按作者查询其公开（SHARED + APPROVED）笔记，用于点击用户头像查看动态；viewerId 可为空 */
    List<EduNote> listPublicNotesByAuthor(Long authorId, Long viewerId);
}
