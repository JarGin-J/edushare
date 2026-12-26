package com.edushare.system.controller;

import com.edushare.common.response.Result;
import com.edushare.security.context.LoginUserContext;
import com.edushare.system.dto.UserBriefDto;
import com.edushare.system.service.UserSocialService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 用户搜索与关注关系接口 */
@Tag(name = "用户社交", description = "用户搜索与关注")
@RestController
@RequestMapping("/api/v1/users")
public class UserSocialController {

    private final UserSocialService userSocialService;

    public UserSocialController(UserSocialService userSocialService) {
        this.userSocialService = userSocialService;
    }

    @Operation(summary = "搜索可关注用户（已认证、启用，排除自己）")
    @GetMapping("/search")
    public Result<List<UserBriefDto>> search(@RequestParam(value = "keyword", required = false) String keyword,
                                             @RequestParam(defaultValue = "false") Boolean onlySchool) {
        return Result.ok(userSocialService.searchUsers(LoginUserContext.getUserId(), keyword, onlySchool));
    }

    @Operation(summary = "关注用户（幂等）")
    @PostMapping("/{id}/follow")
    public Result<Void> follow(@PathVariable("id") Long targetUserId) {
        userSocialService.follow(LoginUserContext.getUserId(), targetUserId);
        return Result.ok();
    }

    @Operation(summary = "取消关注")
    @DeleteMapping("/{id}/follow")
    public Result<Void> unfollow(@PathVariable("id") Long targetUserId) {
        userSocialService.unfollow(LoginUserContext.getUserId(), targetUserId);
        return Result.ok();
    }

    @Operation(summary = "是否关注某用户")
    @GetMapping("/{id}/follow")
    public Result<Boolean> isFollowing(@PathVariable("id") Long targetUserId) {
        return Result.ok(userSocialService.isFollowing(LoginUserContext.getUserId(), targetUserId));
    }

    @Operation(summary = "我关注的用户列表")
    @GetMapping("/following")
    public Result<List<UserBriefDto>> following(@RequestParam(defaultValue = "false") Boolean onlySchool) {
        return Result.ok(userSocialService.listFollowing(LoginUserContext.getUserId(), onlySchool));
    }

    @Operation(summary = "关注我的用户列表")
    @GetMapping("/followers")
    public Result<List<UserBriefDto>> followers() {
        return Result.ok(userSocialService.listFollowers(LoginUserContext.getUserId()));
    }
}
