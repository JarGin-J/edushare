package com.edushare.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.response.Result;
import com.edushare.security.context.LoginUserContext;
import com.edushare.system.dto.AppLandingConfigResponse;
import com.edushare.system.dto.AppLandingConfigSaveRequest;
import com.edushare.system.dto.AppReleaseResponse;
import com.edushare.system.dto.AppReleaseSaveRequest;
import com.edushare.system.dto.AppScreenshot;
import com.edushare.system.entity.AppLandingConfig;
import com.edushare.system.entity.AppRelease;
import com.edushare.system.entity.SysOperationLog;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.AppLandingConfigMapper;
import com.edushare.system.mapper.AppReleaseMapper;
import com.edushare.system.mapper.SysOperationLogMapper;
import com.edushare.system.mapper.SysUserMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * B 端 App 宣传页与版本发布管理（统一前缀 /api/v1/admin/app-release）。
 * 管理员编辑 App 宣传页配置（应用信息、应用截图配宣传语、网页版入口）与版本发布（更新日志、下载地址、强制更新、当前版本）。
 * 下载地址既可直接填写外部 URL，也可填管理端上传 APK 返回的 objectKey（C 端读取时实时重签）。
 * 所有接口需要管理员登录。
 */
@Tag(name = "App发布管理", description = "App 宣传页配置与版本发布")
@RestController
@RequestMapping("/api/v1/admin/app-release")
public class AppReleaseAdminController {

    private static final String CONFIG_KEY = "app_landing";
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AppReleaseMapper releaseMapper;
    private final AppLandingConfigMapper landingMapper;
    private final SysUserMapper userMapper;
    private final SysOperationLogMapper operationLogMapper;
    private final ObjectMapper objectMapper;

    public AppReleaseAdminController(AppReleaseMapper releaseMapper,
                                     AppLandingConfigMapper landingMapper,
                                     SysUserMapper userMapper,
                                     SysOperationLogMapper operationLogMapper,
                                     ObjectMapper objectMapper) {
        this.releaseMapper = releaseMapper;
        this.landingMapper = landingMapper;
        this.userMapper = userMapper;
        this.operationLogMapper = operationLogMapper;
        this.objectMapper = objectMapper;
    }

    /** 统一管理员校验：未登录或非 ADMIN 抛 403。 */
    private SysUser requireAdmin() {
        Long userId = LoginUserContext.getUserId();
        if (userId == null) throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可访问");
        SysUser user = userMapper.selectById(userId);
        if (user == null || !"ADMIN".equals(user.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可访问");
        }
        return user;
    }

    private void writeLog(SysUser admin, String operation, String detail) {
        try {
            SysOperationLog log = new SysOperationLog();
            log.setUserId(admin.getId());
            log.setUsername(admin.getUsername());
            log.setModule("App宣传");
            log.setOperation(operation);
            log.setSuccess(1);
            log.setDetail(detail);
            log.setCreatedAt(LocalDateTime.now());
            operationLogMapper.insert(log);
        } catch (Exception ignore) {
            // 操作日志失败不影响主流程
        }
    }

    private AppLandingConfig getOrCreateConfig() {
        AppLandingConfig config = landingMapper.selectOne(new LambdaQueryWrapper<AppLandingConfig>()
                .eq(AppLandingConfig::getConfigKey, CONFIG_KEY).last("LIMIT 1"));
        if (config == null) {
            config = new AppLandingConfig();
            config.setConfigKey(CONFIG_KEY);
            config.setScreenshotsJson("[]");
            config.setCreatedAt(LocalDateTime.now());
            config.setUpdatedAt(LocalDateTime.now());
            landingMapper.insert(config);
        }
        return config;
    }

    @Operation(summary = "读取 App 宣传页配置")
    @GetMapping("/config")
    public Result<AppLandingConfigResponse> getConfig() {
        requireAdmin();
        AppLandingConfig config = getOrCreateConfig();
        AppLandingConfigResponse resp = new AppLandingConfigResponse();
        resp.setAppName(config.getAppName());
        resp.setTagline(config.getTagline());
        resp.setIntro(config.getIntro());
        resp.setDeveloperTeam(config.getDeveloperTeam());
        resp.setWebUrl(config.getWebUrl());
        resp.setScreenshots(parseScreenshots(config.getScreenshotsJson()));
        return Result.ok(resp);
    }

    @Operation(summary = "保存 App 宣传页配置")
    @PutMapping("/config")
    public Result<Void> saveConfig(@RequestBody AppLandingConfigSaveRequest body) {
        SysUser admin = requireAdmin();
        if (body == null || !StringUtils.hasText(body.getAppName())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "App 名称不能为空");
        }
        AppLandingConfig config = getOrCreateConfig();
        config.setAppName(body.getAppName().trim());
        config.setTagline(trimToNull(body.getTagline()));
        config.setIntro(body.getIntro());
        config.setDeveloperTeam(body.getDeveloperTeam());
        config.setWebUrl(trimToNull(body.getWebUrl()));
        List<AppScreenshot> screenshots = new ArrayList<>();
        if (body.getScreenshots() != null) {
            for (AppScreenshot item : body.getScreenshots()) {
                if (item == null || !StringUtils.hasText(item.getUrl())) continue;
                AppScreenshot shot = new AppScreenshot();
                shot.setUrl(item.getUrl().trim());
                shot.setTagline(trimToNull(item.getTagline()));
                screenshots.add(shot);
            }
        }
        try {
            config.setScreenshotsJson(objectMapper.writeValueAsString(screenshots));
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "截图数据序列化失败");
        }
        config.setUpdatedBy(admin.getId());
        config.setUpdatedAt(LocalDateTime.now());
        landingMapper.updateById(config);
        writeLog(admin, "保存 App 宣传页信息", "appName=" + config.getAppName() + ",screenshots=" + screenshots.size());
        return Result.ok();
    }

    @Operation(summary = "版本列表（含历史更新日志）")
    @GetMapping("/releases")
    public Result<List<AppReleaseResponse>> listReleases() {
        requireAdmin();
        List<AppRelease> list = releaseMapper.selectList(new LambdaQueryWrapper<AppRelease>()
                .orderByDesc(AppRelease::getVersionCode));
        List<AppReleaseResponse> out = new ArrayList<>();
        if (list != null) {
            for (AppRelease release : list) out.add(toResponse(release));
        }
        return Result.ok(out);
    }

    @Operation(summary = "发布或编辑版本")
    @PostMapping("/releases")
    public Result<AppReleaseResponse> saveRelease(@RequestBody AppReleaseSaveRequest body) {
        SysUser admin = requireAdmin();
        if (body == null || body.getVersionCode() == null || body.getVersionCode() <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "版本号(versionCode)必须为正整数");
        }
        if (!StringUtils.hasText(body.getVersionName())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "版本名不能为空");
        }
        if (!StringUtils.hasText(body.getDownloadUrl())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "下载地址不能为空，请填写 URL 或上传 APK");
        }
        AppRelease existing = null;
        if (body.getId() != null) {
            existing = releaseMapper.selectById(body.getId());
            if (existing == null) throw new BizException(ErrorCode.BAD_REQUEST, "版本记录不存在");
        }
        AppRelease duplicated = releaseMapper.selectOne(new LambdaQueryWrapper<AppRelease>()
                .eq(AppRelease::getVersionCode, body.getVersionCode()).last("LIMIT 1"));
        if (duplicated != null && (existing == null || !duplicated.getId().equals(existing.getId()))) {
            throw new BizException(ErrorCode.BAD_REQUEST, "版本号 " + body.getVersionCode() + " 已存在");
        }
        LocalDateTime now = LocalDateTime.now();
        AppRelease release = existing == null ? new AppRelease() : existing;
        release.setVersionCode(body.getVersionCode());
        release.setVersionName(body.getVersionName().trim());
        release.setReleaseNotes(body.getReleaseNotes());
        release.setDownloadUrl(body.getDownloadUrl().trim());
        release.setFileSize(body.getFileSize());
        release.setForceUpdate(Boolean.TRUE.equals(body.getForceUpdate()) ? 1 : 0);
        release.setUpdatedAt(now);
        if (existing == null) {
            release.setIsCurrent(0);
            release.setCreatedAt(now);
            releaseMapper.insert(release);
        } else {
            releaseMapper.updateById(release);
        }
        if (Boolean.TRUE.equals(body.getIsCurrent())) {
            markCurrent(release.getId());
        }
        writeLog(admin, existing == null ? "发布 App 版本" : "编辑 App 版本",
                "versionName=" + release.getVersionName() + ",versionCode=" + release.getVersionCode()
                        + ",current=" + Boolean.TRUE.equals(body.getIsCurrent()));
        return Result.ok(toResponse(releaseMapper.selectById(release.getId())));
    }

    @Operation(summary = "设为当前对外发布版本")
    @PostMapping("/releases/{id}/current")
    public Result<Void> setCurrent(@PathVariable("id") Long id) {
        SysUser admin = requireAdmin();
        AppRelease target = releaseMapper.selectById(id);
        if (target == null) throw new BizException(ErrorCode.BAD_REQUEST, "版本记录不存在");
        markCurrent(id);
        writeLog(admin, "设置当前发布版本", "versionName=" + target.getVersionName() + ",versionCode=" + target.getVersionCode());
        return Result.ok();
    }

    @Operation(summary = "删除版本记录（当前发布版本不可删除）")
    @DeleteMapping("/releases/{id}")
    public Result<Void> deleteRelease(@PathVariable("id") Long id) {
        SysUser admin = requireAdmin();
        AppRelease target = releaseMapper.selectById(id);
        if (target == null) throw new BizException(ErrorCode.BAD_REQUEST, "版本记录不存在");
        if (target.getIsCurrent() != null && target.getIsCurrent() == 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "当前发布版本不能删除，请先切换其他版本为当前版本");
        }
        releaseMapper.deleteById(id);
        writeLog(admin, "删除 App 版本", "versionName=" + target.getVersionName() + ",versionCode=" + target.getVersionCode());
        return Result.ok();
    }

    /** 将指定版本设为当前发布版本，其余版本清除当前标记；首次发布时记录发布时间。 */
    private void markCurrent(Long id) {
        List<AppRelease> all = releaseMapper.selectList(new LambdaQueryWrapper<AppRelease>());
        if (all == null) all = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (AppRelease item : all) {
            boolean target = id.equals(item.getId());
            if (target) {
                item.setIsCurrent(1);
                if (item.getPublishedAt() == null) item.setPublishedAt(now);
                item.setUpdatedAt(now);
                releaseMapper.updateById(item);
            } else if (item.getIsCurrent() != null && item.getIsCurrent() == 1) {
                item.setIsCurrent(0);
                item.setUpdatedAt(now);
                releaseMapper.updateById(item);
            }
        }
    }

    private AppReleaseResponse toResponse(AppRelease release) {
        AppReleaseResponse dto = new AppReleaseResponse();
        if (release == null) return dto;
        dto.setId(release.getId());
        dto.setVersionCode(release.getVersionCode());
        dto.setVersionName(release.getVersionName());
        dto.setReleaseNotes(release.getReleaseNotes());
        dto.setDownloadUrl(release.getDownloadUrl());
        dto.setFileSize(release.getFileSize());
        dto.setForceUpdate(release.getForceUpdate() != null && release.getForceUpdate() == 1);
        dto.setIsCurrent(release.getIsCurrent() != null && release.getIsCurrent() == 1);
        dto.setPublishedAt(release.getPublishedAt() == null ? null : release.getPublishedAt().format(FMT));
        return dto;
    }

    private List<AppScreenshot> parseScreenshots(String json) {
        if (!StringUtils.hasText(json)) return new ArrayList<>();
        try {
            List<AppScreenshot> parsed = objectMapper.readValue(json, new TypeReference<List<AppScreenshot>>() {});
            return parsed == null ? new ArrayList<>() : parsed;
        } catch (Exception ignore) {
            return new ArrayList<>();
        }
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
