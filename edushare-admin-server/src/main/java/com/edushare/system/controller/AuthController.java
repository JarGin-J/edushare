package com.edushare.system.controller;

import com.edushare.common.response.Result;
import com.edushare.system.dto.LoginRequest;
import com.edushare.system.dto.LoginResponse;
import com.edushare.system.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** B 端管理员登录入口。 */
@Tag(name = "管理员认证", description = "B 端管理员登录与令牌刷新")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "管理员登录")
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    @Operation(summary = "刷新令牌")
    @PostMapping("/refresh")
    public Result<LoginResponse> refresh(@RequestParam String refreshToken) {
        return Result.ok(authService.refresh(refreshToken));
    }
}
