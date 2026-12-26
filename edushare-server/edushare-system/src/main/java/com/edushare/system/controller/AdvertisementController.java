package com.edushare.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.response.Result;
import com.edushare.system.dto.AdvertisementResponse;
import com.edushare.system.entity.SysAdvertisement;
import com.edushare.system.mapper.SysAdvertisementMapper;
import com.edushare.storage.service.StorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/**
 * 广告投放配置读取（C 端，供 Web/APP 同步调用）。
 * 仅返回启用广告；无广告或表未迁移时返回空列表，不影响任何现有服务。
 */
@Tag(name = "广告投放", description = "发现页推荐与校园圈广告配置")
@RestController
@RequestMapping("/api/v1/advertisements")
public class AdvertisementController {

    private final SysAdvertisementMapper advertisementMapper;
    private final StorageService storageService;

    public AdvertisementController(SysAdvertisementMapper advertisementMapper, StorageService storageService) {
        this.advertisementMapper = advertisementMapper;
        this.storageService = storageService;
    }

    @Operation(summary = "获取启用的广告配置")
    @GetMapping
    public Result<List<AdvertisementResponse>> list(@RequestParam(required = false) String slot,
                                                   @RequestParam(required = false) String scope) {
        List<AdvertisementResponse> out = new ArrayList<>();
        try {
            // 使用列名 Map 查询，未执行 V22 迁移（缺少 scope / *_frequency 列）时也能正常读取旧广告
            QueryWrapper<SysAdvertisement> q = new QueryWrapper<SysAdvertisement>()
                    .eq("enabled", 1).orderByAsc("sort_order").orderByAsc("id");
            if (StringUtils.hasText(slot)) q.eq("slot", slot.trim());
            for (java.util.Map<String, Object> row : advertisementMapper.selectMaps(q)) {
                String targetUrl = str(row.get("target_url"));
                if (!StringUtils.hasText(targetUrl)) continue;
                String adScope = normalizeScope(str(row.get("scope")));
                if ("SCHOOL".equalsIgnoreCase(trim(scope)) && !("SCHOOL".equals(adScope) || "BOTH".equals(adScope))) continue;
                if ("ALL".equalsIgnoreCase(trim(scope)) && !("ALL".equals(adScope) || "BOTH".equals(adScope))) continue;
                Object override = "SCHOOL".equalsIgnoreCase(trim(scope)) ? row.get("school_frequency") : row.get("all_frequency");
                Integer freq = override == null ? asInt(row.get("frequency")) : asInt(override);
                out.add(new AdvertisementResponse(
                        asLong(row.get("id")), str(row.get("slot")), adScope, str(row.get("title")), resolveMediaUrl(str(row.get("cover_url"))),
                        str(row.get("merchant_name")), resolveMediaUrl(str(row.get("merchant_avatar_url"))), str(row.get("display_text")),
                        targetUrl, effectiveFrequency(freq)));
            }
        } catch (Exception ignore) {
            // 广告表尚未执行迁移时静默降级为空列表，杜绝影响现有接口
            return Result.ok(out);
        }
        return Result.ok(out);
    }

    /** 广告封面/商家头像按 objectKey 或旧签名 URL 动态重签；非存储对象（外链）保持原样。 */
    private String resolveMediaUrl(String raw) {
        if (!StringUtils.hasText(raw)) return raw;
        try {
            String fresh = storageService.publicSignedUrl(raw, 30L * 24 * 3600);
            return fresh != null ? fresh : raw;
        } catch (Exception ignore) {
            return raw;
        }
    }

    /** 兼容旧数据：未配置 scope 时默认 BOTH（两种模式可见） */
    private String normalizeScope(String scope) {
        String s = trim(scope);
        return "SCHOOL".equalsIgnoreCase(s) || "ALL".equalsIgnoreCase(s) ? s.toUpperCase() : "BOTH";
    }

    private String trim(String s) { return s == null ? null : s.trim(); }
    private String str(Object v) { return v == null ? null : String.valueOf(v); }
    private Long asLong(Object v) { return v == null ? null : (v instanceof Number ? ((Number) v).longValue() : Long.valueOf(String.valueOf(v))); }
    private Integer asInt(Object v) { return v == null ? null : (v instanceof Number ? ((Number) v).intValue() : Integer.valueOf(String.valueOf(v))); }

    /** 频率兜底为 20 条一次，范围 1-1000 */
    private int effectiveFrequency(Integer frequency) {
        if (frequency == null || frequency < 1) return 20;
        return Math.min(frequency, 1000);
    }

    @Operation(summary = "广告点击上报（仅用于统计曝光/点击，失败不影响客户端跳转）")
    @PostMapping("/{id}/click")
    public Result<Void> click(@PathVariable Long id) {
        try {
            if (id != null) advertisementMapper.selectById(id);
        } catch (Exception ignore) { }
        return Result.ok();
    }
}
