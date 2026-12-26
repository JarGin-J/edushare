package com.edushare.ai.controller;

import com.edushare.ai.service.AiEnvFileService;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.response.Result;
import com.edushare.security.context.LoginUserContext;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

/** C 端 AI 环境变量文件管理（仅管理员，env 文件由部署挂载）。 */
@Tag(name = "AI 环境变量", description = "管理 C 端 AI env 文件（掩码展示）")
@RestController
@RequestMapping("/api/v1/ai/env")
public class AiEnvController {

    private final AiEnvFileService envFileService;
    private final SysUserMapper userMapper;

    public AiEnvController(AiEnvFileService envFileService, SysUserMapper userMapper) {
        this.envFileService = envFileService;
        this.userMapper = userMapper;
    }

    @Operation(summary = "读取 C 端 AI env 配置（掩码）")
    @GetMapping
    public Result<AiEnvFileService.EnvStatus> status() {
        requireAdmin();
        return Result.ok(envFileService.status());
    }

    @Operation(summary = "更新 C 端 AI env 文件（不回显明文，需重启 C 端服务生效）")
    @PutMapping
    public Result<AiEnvFileService.EnvStatus> update(@RequestBody AiEnvFileService.EnvUpdateRequest body) {
        requireAdmin();
        return Result.ok(envFileService.update(body));
    }

    private void requireAdmin() {
        Long uid = LoginUserContext.getUserId();
        if (uid == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        SysUser user = userMapper.selectById(uid);
        if (user == null || !"ADMIN".equals(user.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可操作");
        }
    }
}
