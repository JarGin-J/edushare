package com.edushare.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.response.Result;
import com.edushare.security.context.LoginUserContext;
import com.edushare.system.dto.AdvertisementSaveRequest;
import com.edushare.system.entity.SysAdvertisement;
import com.edushare.system.entity.SysOperationLog;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysAdvertisementMapper;
import com.edushare.system.mapper.SysOperationLogMapper;
import com.edushare.system.mapper.SysUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** B 端广告投放管理：发布、编辑、启停、频率设置与删除。 */
@Tag(name = "广告管理", description = "发现页推荐与校园圈广告投放")
@RestController
@RequestMapping("/api/v1/admin/advertisements")
public class AdvertisementAdminController {

    private final SysAdvertisementMapper advertisementMapper;
    private final SysUserMapper userMapper;
    private final SysOperationLogMapper operationLogMapper;

    public AdvertisementAdminController(SysAdvertisementMapper advertisementMapper,
                                        SysUserMapper userMapper,
                                        SysOperationLogMapper operationLogMapper) {
        this.advertisementMapper = advertisementMapper;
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

    @Operation(summary = "广告列表")
    @GetMapping
    public Result<Map<String, Object>> list() {
        requireAdmin();
        List<Map<String, Object>> records;
        try {
            // 列名 Map 查询：未执行 V22 迁移时旧广告仍可列出和编辑
            records = new ArrayList<>();
            for (Map<String, Object> row : advertisementMapper.selectMaps(new QueryWrapper<SysAdvertisement>()
                    .orderByAsc("slot").orderByAsc("sort_order").orderByDesc("id"))) {
                Map<String, Object> m = new HashMap<>(row);
                m.put("scope", normalizeScope(str(row.get("scope"))));
                records.add(m);
            }
        } catch (Exception ignore) {
            records = new ArrayList<>();
        }
        Map<String, Object> resp = new HashMap<>();
        resp.put("records", records);
        resp.put("total", records.size());
        return Result.ok(resp);
    }

    @Operation(summary = "发布或编辑广告")
    @PostMapping
    public Result<Void> save(@RequestBody AdvertisementSaveRequest body) {
        SysUser admin = requireAdmin();
        if (body == null) throw new BizException(ErrorCode.BAD_REQUEST, "请求不能为空");
        String title = trim(body.getTitle());
        String merchantName = trim(body.getMerchantName());
        String targetUrl = trim(body.getTargetUrl());
        if (!StringUtils.hasText(title)) throw new BizException(ErrorCode.BAD_REQUEST, "请填写瀑布流标题");
        if (!StringUtils.hasText(merchantName)) throw new BizException(ErrorCode.BAD_REQUEST, "请填写商家名称");
        if (!StringUtils.hasText(targetUrl) || !isHttpUrl(targetUrl)) throw new BizException(ErrorCode.BAD_REQUEST, "请填写有效的广告链接（http/https）");
        String slot = "CAMPUS".equalsIgnoreCase(trim(body.getSlot())) ? "CAMPUS" : "RECOMMEND";
        String scope = normalizeScope(body.getScope());
        Integer schoolFrequency = validFrequency(body.getSchoolFrequency());
        Integer allFrequency = validFrequency(body.getAllFrequency());
        int frequency = body.getFrequency() == null ? 20 : body.getFrequency();
        if (frequency < 1 || frequency > 1000) throw new BizException(ErrorCode.BAD_REQUEST, "出现频率须在 1-1000 之间");
        int enabled = body.getEnabled() == null || body.getEnabled() == 1 ? 1 : 0;
        int sortOrder = body.getSortOrder() == null ? 0 : body.getSortOrder();
        LocalDateTime now = LocalDateTime.now();
        SysAdvertisement ad;
        if (body.getId() != null) {
            ad = advertisementMapper.selectById(body.getId());
            if (ad == null) throw new BizException(ErrorCode.BAD_REQUEST, "广告不存在");
        } else {
            ad = new SysAdvertisement();
            ad.setCreatedBy(admin.getId());
            ad.setCreatedAt(now);
        }
        ad.setTitle(title);
        ad.setCoverUrl(trim(body.getCoverUrl()));
        ad.setMerchantName(merchantName);
        ad.setMerchantAvatarUrl(trim(body.getMerchantAvatarUrl()));
        ad.setDisplayText(trim(body.getDisplayText()));
        ad.setTargetUrl(targetUrl);
        ad.setSlot(slot);
        ad.setScope(scope);
        ad.setSchoolFrequency(schoolFrequency);
        ad.setAllFrequency(allFrequency);
        ad.setFrequency(frequency);
        ad.setEnabled(enabled);
        ad.setSortOrder(sortOrder);
        ad.setUpdatedAt(now);
        if (ad.getId() == null) advertisementMapper.insert(ad);
        else advertisementMapper.updateById(ad);
        log(admin, body.getId() == null ? "发布广告" : "编辑广告",
                "id=" + ad.getId() + ",slot=" + slot + ",scope=" + scope + ",frequency=" + frequency + ",enabled=" + enabled);
        return Result.ok();
    }

    private String str(Object v) { return v == null ? null : String.valueOf(v); }

    private String normalizeScope(String scope) {
        String s = trim(scope);
        return "SCHOOL".equalsIgnoreCase(s) || "ALL".equalsIgnoreCase(s) ? s.toUpperCase() : "BOTH";
    }

    private Integer validFrequency(Integer value) {
        if (value == null) return null;
        if (value < 1 || value > 1000) throw new BizException(ErrorCode.BAD_REQUEST, "出现频率须在 1-1000 之间");
        return value;
    }

    @Operation(summary = "启停广告")
    @PutMapping("/{id}/enabled")
    public Result<Void> setEnabled(@PathVariable Long id, @RequestParam int enabled) {
        SysUser admin = requireAdmin();
        SysAdvertisement ad = advertisementMapper.selectById(id);
        if (ad == null) throw new BizException(ErrorCode.BAD_REQUEST, "广告不存在");
        ad.setEnabled(enabled == 1 ? 1 : 0);
        ad.setUpdatedAt(LocalDateTime.now());
        advertisementMapper.updateById(ad);
        log(admin, "切换广告启停", "id=" + id + ",enabled=" + ad.getEnabled());
        return Result.ok();
    }

    @Operation(summary = "删除广告")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        SysUser admin = requireAdmin();
        advertisementMapper.deleteById(id);
        log(admin, "删除广告", "id=" + id);
        return Result.ok();
    }

    private void log(SysUser admin, String operation, String detail) {
        try {
            SysOperationLog log = new SysOperationLog();
            log.setUserId(admin.getId());
            log.setUsername(admin.getUsername());
            log.setModule("广告管理");
            log.setOperation(operation);
            log.setSuccess(1);
            log.setDetail(detail);
            log.setCreatedAt(LocalDateTime.now());
            operationLogMapper.insert(log);
        } catch (Exception ignore) { }
    }

    private String trim(String s) { return s == null ? "" : s.trim(); }

    private boolean isHttpUrl(String s) {
        return s.startsWith("http://") || s.startsWith("https://");
    }
}
