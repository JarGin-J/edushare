package com.edushare.note.controller;

import com.edushare.common.page.PageResult;
import com.edushare.common.response.Result;
import com.edushare.note.dto.*;
import com.edushare.note.entity.EduNote;
import com.edushare.note.entity.EduNoteComment;
import com.edushare.note.service.NoteService;
import com.edushare.security.context.LoginUserContext;
import com.edushare.storage.dto.StorageObjectResponse;
import com.edushare.storage.service.StorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 笔记接口（设计文档 6.4） */
@Tag(name = "笔记", description = "笔记与互动")
@RestController
@RequestMapping("/api/v1/notes")
public class NoteController {

    private final NoteService noteService;
    private final StorageService storageService;

    public NoteController(NoteService noteService, StorageService storageService) {
        this.noteService = noteService;
        this.storageService = storageService;
    }

    @Operation(summary = "创建笔记")
    @PostMapping
    public Result<EduNote> create(@Valid @RequestBody NoteCreateRequest request) {
        return Result.ok(noteService.createNote(LoginUserContext.getUserId(), request));
    }

    @Operation(summary = "笔记详情（私有笔记仅拥有者可访问）")
    @GetMapping("/{id}")
    public Result<EduNote> detail(@PathVariable Long id) {
        Long userId = LoginUserContext.getUserId();
        EduNote note = noteService.getNote(userId, id);
        // 仅真正打开详情才记 VIEW（listComments/favorite/like 等内部校验不再重复计数）
        noteService.recordView(userId, id);
        return Result.ok(note);
    }

    @Operation(summary = "修改笔记")
    @PutMapping("/{id}")
    public Result<EduNote> update(@PathVariable Long id, @Valid @RequestBody NoteUpdateRequest request) {
        return Result.ok(noteService.updateNote(LoginUserContext.getUserId(), id, request));
    }

    @Operation(summary = "删除本人笔记")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        noteService.deleteNote(LoginUserContext.getUserId(), id);
        return Result.ok();
    }

    @Operation(summary = "分享笔记到课程空间（进入审核）")
    @PostMapping("/{id}/share")
    public Result<Void> share(@PathVariable Long id) {
        noteService.shareNote(LoginUserContext.getUserId(), id);
        return Result.ok();
    }

    @Operation(summary = "收藏笔记")
    @PostMapping("/{id}/favorite")
    public Result<Void> favorite(@PathVariable Long id) {
        noteService.favorite(LoginUserContext.getUserId(), id);
        return Result.ok();
    }

    @Operation(summary = "取消收藏")
    @DeleteMapping("/{id}/favorite")
    public Result<Void> unfavorite(@PathVariable Long id) {
        noteService.unfavorite(LoginUserContext.getUserId(), id);
        return Result.ok();
    }

    @Operation(summary = "设置收藏笔记的掌握状态（NONE / MASTERED / UNMASTERED，须先收藏）")
    @PutMapping("/{id}/mastered")
    public Result<Void> setMastered(@PathVariable Long id, @Valid @RequestBody MasteredStatusRequest request) {
        noteService.setMasteredStatus(LoginUserContext.getUserId(), id, request.getStatus());
        return Result.ok();
    }

    @Operation(summary = "查询当前用户对某笔记的收藏与掌握状态")
    @GetMapping("/{id}/favorite/status")
    public Result<FavoriteStatusResponse> favoriteStatus(@PathVariable Long id) {
        return Result.ok(noteService.favoriteStatus(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "点赞")
    @PostMapping("/{id}/like")
    public Result<Void> like(@PathVariable Long id) {
        noteService.like(LoginUserContext.getUserId(), id, true);
        return Result.ok();
    }

    @Operation(summary = "取消点赞")
    @DeleteMapping("/{id}/like")
    public Result<Void> unlike(@PathVariable Long id) {
        noteService.like(LoginUserContext.getUserId(), id, false);
        return Result.ok();
    }

    @Operation(summary = "添加评论")
    @PostMapping("/{id}/comments")
    public Result<EduNoteComment> addComment(@PathVariable Long id, @Valid @RequestBody CommentRequest request) {
        return Result.ok(noteService.addComment(LoginUserContext.getUserId(), id, request));
    }

    @Operation(summary = "评论列表")
    @GetMapping("/{id}/comments")
    public Result<List<EduNoteComment>> comments(@PathVariable Long id) {
        return Result.ok(noteService.listComments(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "删除评论")
    @DeleteMapping("/{id}/comments/{commentId}")
    public Result<Void> deleteComment(@PathVariable Long id, @PathVariable Long commentId) {
        noteService.deleteComment(LoginUserContext.getUserId(), id, commentId);
        return Result.ok();
    }

    @Operation(summary = "搜索笔记")
    @GetMapping("/search")
    public Result<PageResult<EduNote>> search(NoteQueryRequest request) {
        return Result.ok(noteService.search(LoginUserContext.getUserId(), request));
    }

    @Operation(summary = "按作者查询其公开笔记（点击用户头像查看动态）")
    @GetMapping("/by-author")
    public Result<List<EduNote>> byAuthor(@RequestParam Long authorId) {
        return Result.ok(noteService.listPublicNotesByAuthor(authorId, LoginUserContext.getUserId()));
    }

    @Operation(summary = "上传笔记附件（COS note_file/ 文件夹，返回 URL 供正文 Markdown 引用）")
    @PostMapping("/attachment")
    public Result<StorageObjectResponse> uploadAttachment(
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        return Result.ok(storageService.upload(LoginUserContext.getUserId(), file, "note_file"));
    }
}
