package com.edushare.system.controller;

import com.edushare.common.response.Result;
import com.edushare.security.context.LoginUserContext;
import com.edushare.security.jwt.JwtTokenProvider;
import com.edushare.system.dto.*;
import com.edushare.system.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** 用户认证接口（设计文档 6.1） */
@Tag(name = "认证", description = "注册 / 登录 / 退出")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthController(AuthService authService, JwtTokenProvider jwtTokenProvider) {
        this.authService = authService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Operation(summary = "注册")
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return Result.ok();
    }

    @Operation(summary = "登录并返回 JWT")
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    @Operation(summary = "刷新 access token")
    @PostMapping("/refresh")
    public Result<LoginResponse> refresh(@RequestBody RefreshRequest request) {
        return Result.ok(authService.refresh(request.getRefreshToken()));
    }

    @Operation(summary = "退出（仅作废当前设备会话）")
    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        Long userId = LoginUserContext.getUserId();
        String sessionId = null;
        if (authorization != null && authorization.startsWith("Bearer ")) {
            try {
                sessionId = jwtTokenProvider.getSessionId(authorization.substring(7));
            } catch (Exception ignore) {
                // 解析失败按无 sessionId 处理
            }
        }
        authService.logout(userId, sessionId);
        return Result.ok();
    }

    @Operation(summary = "修改密码")
    @PostMapping("/change-password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(LoginUserContext.getUserId(), request);
        return Result.ok();
    }
}
