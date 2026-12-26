package com.edushare.notification.controller;

import com.edushare.common.response.Result;
import com.edushare.notification.dto.NotificationResponse;
import com.edushare.notification.dto.WatchedNoteDto;
import com.edushare.notification.dto.WatchStatusResponse;
import com.edushare.notification.service.NotificationService;
import com.edushare.security.context.LoginUserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 笔记插眼与站内消息接口 */
@Tag(name = "笔记插眼与消息", description = "插眼订阅评论更新、关注发布提醒、站内未读提醒")
@RestController
@RequestMapping("/api/v1")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Operation(summary = "插眼笔记（有新评论会提醒）")
    @PostMapping("/notes/{id}/watch")
    public Result<Void> watch(@PathVariable Long id) {
        notificationService.watch(LoginUserContext.getUserId(), id);
        return Result.ok();
    }

    @Operation(summary = "取消插眼")
    @DeleteMapping("/notes/{id}/watch")
    public Result<Void> unwatch(@PathVariable Long id) {
        notificationService.unwatch(LoginUserContext.getUserId(), id);
        return Result.ok();
    }

    @Operation(summary = "查询当前用户是否插眼该笔记")
    @GetMapping("/notes/{id}/watch")
    public Result<WatchStatusResponse> watchStatus(@PathVariable Long id) {
        boolean watching = notificationService.isWatching(LoginUserContext.getUserId(), id);
        WatchStatusResponse resp = new WatchStatusResponse();
        resp.setWatching(watching);
        return Result.ok(resp);
    }

    @Operation(summary = "我插眼的笔记列表（发现页关注/插眼 Tab）")
    @GetMapping("/notes/watched")
    public Result<List<WatchedNoteDto>> watchedNotes() {
        return Result.ok(notificationService.listWatched(LoginUserContext.getUserId()));
    }

    @Operation(summary = "我的消息列表")
    @GetMapping("/notifications")
    public Result<List<NotificationResponse>> listMine(
            @RequestParam(value = "limit", required = false, defaultValue = "50") int limit) {
        return Result.ok(notificationService.listMine(LoginUserContext.getUserId(), limit));
    }

    @Operation(summary = "未读消息数")
    @GetMapping("/notifications/unread-count")
    public Result<Long> unreadCount() {
        return Result.ok(notificationService.unreadCount(LoginUserContext.getUserId()));
    }

    @Operation(summary = "标记单条消息已读")
    @PostMapping("/notifications/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        notificationService.markRead(LoginUserContext.getUserId(), id);
        return Result.ok();
    }

    @Operation(summary = "全部消息标为已读")
    @PostMapping("/notifications/read-all")
    public Result<Void> markAllRead() {
        notificationService.markAllRead(LoginUserContext.getUserId());
        return Result.ok();
    }
}
