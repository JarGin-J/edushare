package com.edushare.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.response.Result;
import com.edushare.system.dto.SplashResponse;
import com.edushare.system.entity.AppSplashConfig;
import com.edushare.system.mapper.AppSplashConfigMapper;
import com.edushare.storage.service.StorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** App 开屏图配置读取（C 端，供 App 启动与预缓存调用）。 */
@Tag(name = "App配置", description = "开屏图等 App 端配置")
@RestController
@RequestMapping("/api/v1/app-config")
public class AppConfigController {

    private static final String KEY_SPLASH = "splash_image";
    /** 开屏图签名 URL 有效期：30 天；每次读取配置时重签，永不过期 */
    private static final long SPLASH_URL_EXPIRE_SECONDS = 30L * 24 * 3600;
    private final AppSplashConfigMapper configMapper;
    private final StorageService storageService;

    public AppConfigController(AppSplashConfigMapper configMapper, StorageService storageService) {
        this.configMapper = configMapper;
        this.storageService = storageService;
    }

    @Operation(summary = "获取开屏图配置")
    @GetMapping("/splash")
    public Result<SplashResponse> splash() {
        AppSplashConfig config = configMapper.selectOne(new LambdaQueryWrapper<AppSplashConfig>()
                .eq(AppSplashConfig::getConfigKey, KEY_SPLASH).last("LIMIT 1"));
        if (config == null || config.getEnabled() == null || config.getEnabled() != 1
                || config.getImageUrl() == null || config.getImageUrl().isBlank()) {
            return Result.ok(new SplashResponse(null, false));
        }
        return Result.ok(new SplashResponse(freshUrl(config), true));
    }

    /** 按对象 key 重新签发 30 天有效 URL；手工填写的外部 URL 原样返回。 */
    private String freshUrl(AppSplashConfig config) {
        String stored = config.getImageUrl();
        try {
            Long operatorId = config.getUpdatedBy() != null ? config.getUpdatedBy() : 1L;
            return storageService.resignUrl(operatorId, stored, SPLASH_URL_EXPIRE_SECONDS);
        } catch (Exception e) {
            return stored;
        }
    }
}
