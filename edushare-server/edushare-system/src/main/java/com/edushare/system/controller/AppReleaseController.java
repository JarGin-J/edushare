package com.edushare.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.response.Result;
import com.edushare.storage.service.StorageService;
import com.edushare.system.dto.AppLandingResponse;
import com.edushare.system.dto.AppReleaseResponse;
import com.edushare.system.dto.AppScreenshot;
import com.edushare.system.entity.AppLandingConfig;
import com.edushare.system.entity.AppRelease;
import com.edushare.system.mapper.AppLandingConfigMapper;
import com.edushare.system.mapper.AppReleaseMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * App 版本与宣传页（C 端公开只读）。
 * App 检查更新读 /latest；Web/App 宣传落地页读 /landing。
 * 下载地址可为外部直链 URL 或上传 APK 后的 objectKey，后者每次读取实时重签，避免签名过期。
 * 表尚未迁移或读取异常时降级返回空结果，不影响现有服务。
 */
@Tag(name = "App发布", description = "App 版本更新检查与宣传页落地数据")
@RestController
@RequestMapping("/api/v1/app-release")
public class AppReleaseController {

    private static final String CONFIG_KEY = "app_landing";
    private static final long DOWNLOAD_URL_EXPIRE_SECONDS = 7L * 24 * 3600;
    private static final long MEDIA_URL_EXPIRE_SECONDS = 30L * 24 * 3600;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AppReleaseMapper releaseMapper;
    private final AppLandingConfigMapper landingMapper;
    private final StorageService storageService;
    private final ObjectMapper objectMapper;

    public AppReleaseController(AppReleaseMapper releaseMapper,
                                AppLandingConfigMapper landingMapper,
                                StorageService storageService,
                                ObjectMapper objectMapper) {
        this.releaseMapper = releaseMapper;
        this.landingMapper = landingMapper;
        this.storageService = storageService;
        this.objectMapper = objectMapper;
    }

    @Operation(summary = "App 最新版本（App 内检查更新）")
    @GetMapping("/latest")
    public Result<AppReleaseResponse> latest() {
        try {
            List<AppRelease> releases = releaseMapper.selectList(new LambdaQueryWrapper<AppRelease>()
                    .orderByDesc(AppRelease::getVersionCode));
            if (releases == null || releases.isEmpty()) {
                return Result.ok(null);
            }
            AppRelease current = pickCurrent(releases);
            AppLandingConfig config = landingMapper.selectOne(new LambdaQueryWrapper<AppLandingConfig>()
                    .eq(AppLandingConfig::getConfigKey, CONFIG_KEY).last("LIMIT 1"));
            return Result.ok(toResponse(current, config == null ? null : config.getAppName()));
        } catch (Exception e) {
            return Result.ok(null);
        }
    }

    @Operation(summary = "App 宣传页落地数据（应用信息 + 应用截图 + 最新版本 + 历史更新日志）")
    @GetMapping("/landing")
    public Result<AppLandingResponse> landing() {
        AppLandingResponse resp = new AppLandingResponse();
        try {
            AppLandingConfig config = landingMapper.selectOne(new LambdaQueryWrapper<AppLandingConfig>()
                    .eq(AppLandingConfig::getConfigKey, CONFIG_KEY).last("LIMIT 1"));
            if (config != null) {
                resp.setAppName(config.getAppName());
                resp.setTagline(config.getTagline());
                resp.setIntro(config.getIntro());
                resp.setDeveloperTeam(config.getDeveloperTeam());
                resp.setWebUrl(config.getWebUrl());
                resp.setScreenshots(parseScreenshots(config.getScreenshotsJson()));
            }
            List<AppRelease> releases = releaseMapper.selectList(new LambdaQueryWrapper<AppRelease>()
                    .orderByDesc(AppRelease::getVersionCode));
            if (releases != null && !releases.isEmpty()) {
                resp.setLatest(toResponse(pickCurrent(releases), resp.getAppName()));
                List<AppReleaseResponse> history = new ArrayList<>();
                for (AppRelease release : releases) {
                    history.add(toResponse(release, resp.getAppName()));
                }
                resp.setHistory(history);
            }
        } catch (Exception ignore) {
            // 表尚未迁移时降级为空落地数据
        }
        return Result.ok(resp);
    }

    /** 当前发布版本：优先 is_current=1，否则取版本号最大的记录 */
    private AppRelease pickCurrent(List<AppRelease> releases) {
        for (AppRelease release : releases) {
            if (release.getIsCurrent() != null && release.getIsCurrent() == 1) {
                return release;
            }
        }
        return releases.get(0);
    }

    private AppReleaseResponse toResponse(AppRelease release, String appName) {
        AppReleaseResponse dto = new AppReleaseResponse();
        if (release == null) return dto;
        dto.setId(release.getId());
        dto.setAppName(appName);
        dto.setVersionCode(release.getVersionCode());
        dto.setVersionName(release.getVersionName());
        dto.setReleaseNotes(release.getReleaseNotes());
        dto.setDownloadUrl(freshUrl(release.getDownloadUrl(), DOWNLOAD_URL_EXPIRE_SECONDS));
        dto.setFileSize(release.getFileSize());
        dto.setForceUpdate(release.getForceUpdate() != null && release.getForceUpdate() == 1);
        dto.setIsCurrent(release.getIsCurrent() != null && release.getIsCurrent() == 1);
        dto.setPublishedAt(formatTime(release.getPublishedAt()));
        return dto;
    }

    /** 应用截图 JSON 解析并重签图片地址（失败时返回空列表） */
    private List<AppScreenshot> parseScreenshots(String json) {
        List<AppScreenshot> out = new ArrayList<>();
        if (!StringUtils.hasText(json)) return out;
        try {
            List<AppScreenshot> parsed = objectMapper.readValue(json, new TypeReference<List<AppScreenshot>>() {});
            if (parsed == null) return out;
            for (AppScreenshot item : parsed) {
                if (item == null || !StringUtils.hasText(item.getUrl())) continue;
                item.setUrl(freshUrl(item.getUrl(), MEDIA_URL_EXPIRE_SECONDS));
                out.add(item);
            }
        } catch (Exception ignore) {
            // JSON 异常时返回空截图列表
        }
        return out;
    }

    /** 存储对象（纯 objectKey 或历史签名 URL）按需重签；外部直链 URL 原样返回 */
    private String freshUrl(String raw, long expireSeconds) {
        if (!StringUtils.hasText(raw)) return raw;
        String value = raw.trim();
        String signed = storageService.publicSignedUrl(value, expireSeconds);
        return StringUtils.hasText(signed) ? signed : value;
    }

    private String formatTime(LocalDateTime time) {
        return time == null ? null : time.format(FMT);
    }
}
