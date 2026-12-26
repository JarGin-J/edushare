package com.edushare.system.controller;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.response.Result;
import com.edushare.security.context.LoginUserContext;
import com.edushare.system.dto.UpdateProfileRequest;
import com.edushare.system.dto.UserInfoResponse;
import com.edushare.system.dto.UserProfileResponse;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysUserMapper;
import com.edushare.system.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

/** 当前用户资料接口（设计文档 6.1） */
@Tag(name = "用户", description = "个人资料")
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final AuthService authService;
    private final SysUserMapper userMapper;

    public UserController(AuthService authService, SysUserMapper userMapper) {
        this.authService = authService;
        this.userMapper = userMapper;
    }

    @Operation(summary = "当前用户信息")
    @GetMapping("/me")
    public Result<UserInfoResponse> me() {
        return Result.ok(authService.getProfile(LoginUserContext.getUserId()));
    }

    @Operation(summary = "修改个人资料")
    @PutMapping("/me")
    public Result<Void> update(@RequestBody UpdateProfileRequest request) {
        authService.updateProfile(LoginUserContext.getUserId(), request);
        return Result.ok();
    }

    @Operation(summary = "上传用户头像（COS avatar/ 文件夹，自动写入用户资料）")
    @PostMapping("/avatar")
    public Result<String> uploadAvatar(@RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        return Result.ok(authService.uploadAvatar(LoginUserContext.getUserId(), file));
    }

    @Operation(summary = "用户公开资料（仅公开字段，不含密码）")
    @GetMapping("/{id}/profile")
    public Result<UserProfileResponse> profile(@PathVariable Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        UserProfileResponse resp = new UserProfileResponse();
        resp.setId(user.getId());
        resp.setUsername(user.getUsername());
        resp.setNickname(user.getNickname());
        resp.setAvatar(user.getAvatar());
        resp.setBio(user.getBio());
        resp.setCertStatus(user.getCertStatus());
        return Result.ok(resp);
    }
}
