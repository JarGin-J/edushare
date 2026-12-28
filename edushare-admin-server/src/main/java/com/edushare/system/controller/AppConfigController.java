package com.edushare.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.response.Result;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.reactive.function.client.WebClient;
import com.edushare.security.context.LoginUserContext;
import com.edushare.system.dto.SplashResponse;
import com.edushare.system.dto.SplashSaveRequest;
import com.edushare.system.entity.AppSplashConfig;
import com.edushare.system.entity.SysOperationLog;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.AppSplashConfigMapper;
import com.edushare.system.mapper.SysOperationLogMapper;
import com.edushare.system.mapper.SysUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/** B 端 App 开屏图配置管理。 */
@Tag(name = "App配置管理", description = "开屏图配置")
@RestController
@RequestMapping("/api/v1/admin/app-config")
public class AppConfigController {

    private static final String KEY_SPLASH = "splash_image";
    private final ObjectMapper objectMapper = new ObjectMapper();
    @Value("${edushare.core.base-url:https://api.example.com}")
    private String coreBaseUrl;
    private final AppSplashConfigMapper configMapper;
    private final SysUserMapper userMapper;
    private final SysOperationLogMapper operationLogMapper;

    public AppConfigController(AppSplashConfigMapper configMapper,
                               SysUserMapper userMapper,
                               SysOperationLogMapper operationLogMapper) {
        this.configMapper = configMapper;
        this.userMapper = userMapper;
        this.operationLogMapper = operationLogMapper;
    }

    private SysUser requireAdmin() {
        Long userId = LoginUserContext.getUserId();
        if (userId == null) throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可访问");
        SysUser user = userMapper.selectById(userId);
        if (user == null || !"ADMIN".equals(user.getRole())) throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可访问");
        return user;
    }

    private AppSplashConfig getOrCreate() {
        AppSplashConfig config = configMapper.selectOne(new LambdaQueryWrapper<AppSplashConfig>()
                .eq(AppSplashConfig::getConfigKey, KEY_SPLASH).last("LIMIT 1"));
        if (config == null) {
            config = new AppSplashConfig();
            config.setConfigKey(KEY_SPLASH);
            config.setEnabled(0);
            config.setCreatedAt(LocalDateTime.now());
            configMapper.insert(config);
        }
        return config;
    }

    @Operation(summary = "读取开屏图配置")
    @GetMapping("/splash")
    public Result<SplashResponse> getSplash() {
        requireAdmin();
        AppSplashConfig config = getOrCreate();
        boolean enabled = config.getEnabled() != null && config.getEnabled() == 1;
        String url = config.getImageUrl();
        if (enabled && StringUtils.hasText(url)) {
            try {
                String resp = WebClient.builder().baseUrl(coreBaseUrl).build().get()
                        .uri("/api/v1/app-config/splash")
                        .retrieve().bodyToMono(String.class).block();
                if (resp != null) {
                    String fresh = objectMapper.readTree(resp).path("data").path("imageUrl").asText(null);
                    if (StringUtils.hasText(fresh)) url = fresh;
                }
            } catch (Exception ignore) { }
        }
        return Result.ok(new SplashResponse(url, enabled));
    }

    @Operation(summary = "保存开屏图配置")
    @PostMapping("/splash")
    public Result<Void> saveSplash(@RequestBody SplashSaveRequest body) {
        SysUser admin = requireAdmin();
        if (body == null || !StringUtils.hasText(body.getImageUrl())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "图片地址不能为空");
        }
        AppSplashConfig config = getOrCreate();
        config.setImageUrl(body.getImageUrl().trim());
        config.setEnabled(body.getEnabled() == null || body.getEnabled() == 1 ? 1 : 0);
        config.setUpdatedBy(admin.getId());
        config.setUpdatedAt(LocalDateTime.now());
        configMapper.updateById(config);
        try {
            SysOperationLog log = new SysOperationLog();
            log.setUserId(admin.getId());
            log.setUsername(admin.getUsername());
            log.setModule("App配置");
            log.setOperation("设置开屏图");
            log.setSuccess(1);
            log.setDetail("imageUrl=" + config.getImageUrl() + ",enabled=" + config.getEnabled());
            log.setCreatedAt(LocalDateTime.now());
            operationLogMapper.insert(log);
        } catch (Exception ignore) { }
        return Result.ok();
    }
}
