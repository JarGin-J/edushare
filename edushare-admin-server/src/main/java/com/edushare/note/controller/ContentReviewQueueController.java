package com.edushare.note.controller;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.response.Result;
import com.edushare.note.dto.ContentReviewItem;
import com.edushare.note.dto.ReviewQueueActionRequest;
import com.edushare.note.service.CampusPostService;
import com.edushare.note.service.ContentReviewQueueService;
import com.edushare.security.context.LoginUserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** B 端内容审核工作台：读取 Redis 待审队列、审核完成后出队 */
@Tag(name = "内容审核队列", description = "B 端审核工作台：Redis 待审内容列表与出队")
@RestController
@RequestMapping("/api/v1/admin/review-queue")
public class ContentReviewQueueController {

    private final ContentReviewQueueService queueService;
    private final CampusPostService campusPostService;

    public ContentReviewQueueController(ContentReviewQueueService queueService,
                                        CampusPostService campusPostService) {
        this.queueService = queueService;
        this.campusPostService = campusPostService;
    }

    private void requireAdmin() {
        // admin 角色判定由 B 端网关/管理端统一登录态保证；此处仅校验登录
        if (LoginUserContext.getUserId() == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
    }

    @Operation(summary = "待审内容列表")
    @GetMapping
    public Result<List<ContentReviewItem>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        requireAdmin();
        return Result.ok(queueService.list(page, size));
    }

    @Operation(summary = "待审总数")
    @GetMapping("/count")
    public Result<Long> count() {
        requireAdmin();
        return Result.ok(queueService.size());
    }

    @Operation(summary = "审核完成后出队")
    @PostMapping("/remove")
    public Result<Void> remove(@RequestBody ReviewQueueActionRequest request) {
        requireAdmin();
        queueService.remove(request.getType(), request.getBizId());
        return Result.ok();
    }

    @Operation(summary = "审核校园帖并固化 SQL 状态")
    @PostMapping("/campus-post/audit")
    public Result<Void> auditCampusPost(@RequestBody ReviewQueueActionRequest request) {
        requireAdmin();
        campusPostService.auditPost(LoginUserContext.getUserId(), request.getBizId(), request.getDecision());
        return Result.ok();
    }
}
