package com.edushare.note.controller;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.page.PageResult;
import com.edushare.common.response.Result;
import com.edushare.note.dto.CampusCommentDTO;
import com.edushare.note.dto.CampusCommentRequest;
import com.edushare.note.dto.CampusPostCreateRequest;
import com.edushare.note.dto.CampusPostDTO;
import com.edushare.note.service.CampusPostService;
import com.edushare.security.context.LoginUserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** 校园圈接口（独立表 campus_post，本轮提供发帖/列表/删除） */
@Tag(name = "校园圈", description = "校园圈帖子：发帖、列表、删除")
@RestController
@RequestMapping("/api/v1/campus")
public class CampusPostController {

    private final CampusPostService campusPostService;

    public CampusPostController(CampusPostService campusPostService) {
        this.campusPostService = campusPostService;
    }

    @Operation(summary = "发布校园圈帖子（仅认证用户）")
    @PostMapping("/posts")
    public Result<Long> publish(@Valid @RequestBody CampusPostCreateRequest request) {
        return Result.ok(campusPostService.publish(LoginUserContext.getUserId(), request));
    }

    @Operation(summary = "编辑校园圈帖子（仅作者本人）")
    @PutMapping("/posts/{id}")
    public Result<CampusPostDTO> update(@PathVariable Long id, @Valid @RequestBody CampusPostCreateRequest request) {
        return Result.ok(campusPostService.update(LoginUserContext.getUserId(), id, request));
    }

    @Operation(summary = "校园圈帖子列表（onlySchool 默认 true，按时间倒序分页）")
    @GetMapping("/posts")
    public Result<PageResult<CampusPostDTO>> list(
            @RequestParam(required = false, defaultValue = "true") Boolean onlySchool,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false, defaultValue = "false") Boolean mineOnly) {
        return Result.ok(campusPostService.list(LoginUserContext.getUserId(), onlySchool, page, size, mineOnly));
    }

    @Operation(summary = "按 id 查校园圈帖子详情")
    @GetMapping("/posts/{id}")
    public Result<CampusPostDTO> detail(@PathVariable Long id) {
        CampusPostDTO dto = campusPostService.getPostById(id, LoginUserContext.getUserId());
        if (dto == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在或已删除");
        }
        return Result.ok(dto);
    }

    @Operation(summary = "点赞校园圈帖子（仅认证用户）")
    @PostMapping("/posts/{id}/like")
    public Result<Void> like(@PathVariable Long id) {
        campusPostService.like(LoginUserContext.getUserId(), id, true);
        return Result.ok();
    }

    @Operation(summary = "取消点赞校园圈帖子（仅认证用户）")
    @DeleteMapping("/posts/{id}/like")
    public Result<Void> unlike(@PathVariable Long id) {
        campusPostService.like(LoginUserContext.getUserId(), id, false);
        return Result.ok();
    }

    @Operation(summary = "发表校园圈评论（仅认证用户，支持楼中楼）")
    @PostMapping("/posts/{id}/comments")
    public Result<CampusCommentDTO> addComment(@PathVariable Long id, @Valid @RequestBody CampusCommentRequest request) {
        return Result.ok(campusPostService.addComment(LoginUserContext.getUserId(), id, request));
    }

    @Operation(summary = "校园圈评论列表")
    @GetMapping("/posts/{id}/comments")
    public Result<java.util.List<CampusCommentDTO>> comments(@PathVariable Long id) {
        return Result.ok(campusPostService.listComments(id));
    }

    @Operation(summary = "删除校园圈评论")
    @DeleteMapping("/posts/{id}/comments/{commentId}")
    public Result<Void> deleteComment(@PathVariable Long id, @PathVariable Long commentId) {
        campusPostService.deleteComment(LoginUserContext.getUserId(), id, commentId);
        return Result.ok();
    }

    @Operation(summary = "删除本人校园圈帖子")
    @DeleteMapping("/posts/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        campusPostService.delete(LoginUserContext.getUserId(), id);
        return Result.ok();
    }
}
