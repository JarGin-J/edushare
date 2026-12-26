package com.edushare.system.controller;

import com.edushare.common.response.Result;
import com.edushare.security.context.LoginUserContext;
import com.edushare.system.dto.UserInfoResponse;
import com.edushare.system.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** B 端当前登录管理员信息。 */
@Tag(name = "管理员", description = "当前登录管理员信息")
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final AuthService authService;

    public UserController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "当前管理员信息")
    @GetMapping("/me")
    public Result<UserInfoResponse> me() {
        return Result.ok(authService.getProfile(LoginUserContext.getUserId()));
    }
}
