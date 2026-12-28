package com.edushare.app.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.edushare.app.controller.dto.AiKeyDto;
import com.edushare.app.controller.dto.AiKeyRequest;
import com.edushare.app.controller.dto.AiReviewRequest;
import com.edushare.app.controller.dto.AiReviewResultDto;
import com.edushare.app.controller.dto.AdminCampusPostDto;
import com.edushare.app.controller.dto.AdminNoteDto;
import com.edushare.app.controller.dto.AdminOperationLogDto;
import com.edushare.app.controller.dto.AdminOverviewDto;
import com.edushare.app.controller.dto.AdminUserDto;
import com.edushare.app.controller.dto.UserStatusRequest;
import com.edushare.app.entity.AiApiKey;
import com.edushare.app.mapper.AiApiKeyMapper;
import com.edushare.app.mapper.CampusPostPurgeMapper;
import com.edushare.ai.provider.AiProvider;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.page.PageResult;
import com.edushare.common.response.Result;
import com.edushare.note.entity.CampusPost;
import com.edushare.note.entity.EduNote;
import com.edushare.note.mapper.CampusPostMapper;
import com.edushare.note.mapper.EduNoteMapper;
import com.edushare.security.context.LoginUserContext;
import com.edushare.system.entity.EduSchool;
import com.edushare.system.entity.EduSchoolVerifyRequest;
import com.edushare.system.entity.EduUserBehavior;
import com.edushare.system.entity.SysOperationLog;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.EduSchoolMapper;
import com.edushare.system.mapper.EduSchoolVerifyRequestMapper;
import com.edushare.system.mapper.EduUserBehaviorMapper;
import com.edushare.system.mapper.SysOperationLogMapper;
import com.edushare.system.mapper.SysUserMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * B 端管理端接口（统一前缀 /api/v1/admin）。
 * 全部接口需要登录且 role=ADMIN；仅负责管理端专用端点，
 * 审核队列 /api/v1/admin/review-queue 等既有端点仍在各自模块，不重复暴露。
 */
@Tag(name = "B端管理", description = "管理员用户/内容/日志/统计/AI密钥管理")
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final SysUserMapper userMapper;
    private final EduNoteMapper noteMapper;
    private final CampusPostMapper campusPostMapper;
    private final SysOperationLogMapper operationLogMapper;
    private final EduUserBehaviorMapper behaviorMapper;
    private final EduSchoolMapper schoolMapper;
    private final EduSchoolVerifyRequestMapper schoolVerifyMapper;
    private final AiApiKeyMapper aiKeyMapper;
    private final CampusPostPurgeMapper campusPostPurgeMapper;
    private final ObjectMapper objectMapper;

    /** C 端核心服务地址：代理 C 端 AI env 配置读写。 */
    @Value("${edushare.core.base-url:https://api.example.com}")
    private String coreBaseUrl;

    /** AI 提供者可能未配置/不可用；允许为 null，以便预审核接口退化为 MANUAL_REVIEW。 */
    @Autowired(required = false)
    private AiProvider aiProvider;

    public AdminController(SysUserMapper userMapper,
                           EduNoteMapper noteMapper,
                           CampusPostMapper campusPostMapper,
                           SysOperationLogMapper operationLogMapper,
                           EduUserBehaviorMapper behaviorMapper,
                           EduSchoolMapper schoolMapper,
                           EduSchoolVerifyRequestMapper schoolVerifyMapper,
                           AiApiKeyMapper aiKeyMapper,
                           CampusPostPurgeMapper campusPostPurgeMapper,
                           ObjectMapper objectMapper) {
        this.userMapper = userMapper;
        this.noteMapper = noteMapper;
        this.campusPostMapper = campusPostMapper;
        this.operationLogMapper = operationLogMapper;
        this.behaviorMapper = behaviorMapper;
        this.schoolMapper = schoolMapper;
        this.schoolVerifyMapper = schoolVerifyMapper;
        this.aiKeyMapper = aiKeyMapper;
        this.campusPostPurgeMapper = campusPostPurgeMapper;
        this.objectMapper = objectMapper;
    }

    /** 统一管理员校验：未登录或非 ADMIN 抛 403。 */
    private SysUser requireAdmin() {
        Long userId = LoginUserContext.getUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可访问");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null || !"ADMIN".equals(user.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可访问");
        }
        return user;
    }

    private static int normalizePage(int page) {
        return page < 1 ? 1 : page;
    }

    private static int normalizeSize(int size) {
        return size < 1 ? 20 : size;
    }

    /** 记录管理员操作日志，写入失败不影响主业务。 */
    private void recordOperation(String module, String operation, boolean success, String detail) {
        try {
            Long userId = LoginUserContext.getUserId();
            SysUser admin = userId == null ? null : userMapper.selectById(userId);
            SysOperationLog entry = new SysOperationLog();
            entry.setUserId(userId);
            entry.setUsername(admin == null ? null : admin.getUsername());
            entry.setModule(module);
            entry.setOperation(operation);
            entry.setSuccess(success ? 1 : 0);
            entry.setDetail(detail);
            entry.setCreatedAt(LocalDateTime.now());
            operationLogMapper.insert(entry);
        } catch (Exception ignore) { }
    }

    // ------------------------------------------------------------------ 学校认证人工审核（姓名/学校/学信网截图）

    @Operation(summary = "管理员：待审核学校认证明细（含姓名、学校、学信网截图）")
    @GetMapping("/certification/pending-details")
    public Result<List<java.util.Map<String, Object>>> certificationPendingDetails() {
        requireAdmin();
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getCertStatus, "PENDING")
                .eq(SysUser::getDeleted, 0)
                .orderByAsc(SysUser::getId));
        List<java.util.Map<String, Object>> out = new ArrayList<>();
        for (SysUser u : users) {
            java.util.Map<String, Object> m = new java.util.HashMap<>();
            m.put("userId", u.getId());
            m.put("username", u.getUsername());
            m.put("certRealName", u.getCertRealName());
            m.put("certReportImageUrl", u.getCertReportImageUrl());
            m.put("certSchoolId", u.getCertSchoolId());
            EduSchool school = u.getCertSchoolId() == null ? null : schoolMapper.selectById(u.getCertSchoolId());
            m.put("certSchoolName", school == null ? null : school.getSchoolName());
            m.put("createdAt", u.getUpdatedAt());
            out.add(m);
        }
        return Result.ok(out);
    }

    // ------------------------------------------------------------------ 用户管理

    @Operation(summary = "用户列表")
    @GetMapping("/users")
    public Result<PageResult<AdminUserDto>> users(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String certStatus) {
        requireAdmin();
        int p = normalizePage(page);
        int s = normalizeSize(size);
        LambdaQueryWrapper<SysUser> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            w.and(q -> q.like(SysUser::getUsername, keyword).or().like(SysUser::getNickname, keyword));
        }
        if (StringUtils.hasText(certStatus)) {
            w.eq(SysUser::getCertStatus, certStatus);
        }
        w.orderByDesc(SysUser::getCreatedAt);
        IPage<SysUser> result = userMapper.selectPage(new Page<>(p, s), w);
        List<AdminUserDto> records = result.getRecords().stream().map(this::toUserDto).collect(Collectors.toList());
        return Result.ok(PageResult.of(records, result.getTotal(), p, s));
    }

    private AdminUserDto toUserDto(SysUser u) {
        AdminUserDto dto = new AdminUserDto();
        dto.setId(u.getId());
        dto.setUsername(u.getUsername());
        dto.setNickname(u.getNickname());
        dto.setAvatar(u.getAvatar());
        dto.setRole(u.getRole());
        dto.setCertStatus(u.getCertStatus());
        dto.setCertRealName(u.getCertRealName());
        dto.setCertSchoolId(u.getCertSchoolId());
        dto.setStatus(u.getStatus());
        dto.setCreatedAt(u.getCreatedAt());
        return dto;
    }

    @Operation(summary = "封禁/解封用户")
    @PutMapping("/users/{id}/status")
    public Result<Void> updateUserStatus(@PathVariable Long id, @RequestBody UserStatusRequest body) {
        SysUser admin = requireAdmin();
        if (admin.getId().equals(id)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不能封禁/解封自己");
        }
        if (body == null || body.getStatus() == null
                || (body.getStatus() != 0 && body.getStatus() != 1)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "status 必须为 0 或 1");
        }
        SysUser user = new SysUser();
        user.setId(id);
        user.setStatus(body.getStatus());
        userMapper.updateById(user);
        try {
            SysOperationLog entry = new SysOperationLog();
            entry.setUserId(admin.getId());
            entry.setUsername(admin.getUsername());
            entry.setModule("用户管理");
            entry.setOperation(body.getStatus() == 0 ? "封禁用户" : "解封用户");
            entry.setSuccess(1);
            entry.setDetail("userId=" + id + ",status=" + body.getStatus());
            entry.setCreatedAt(LocalDateTime.now());
            operationLogMapper.insert(entry);
        } catch (Exception ignore) { }
        return Result.ok();
    }

    // ------------------------------------------------------------------ 笔记管理

    @Operation(summary = "笔记列表")
    @GetMapping("/notes")
    public Result<PageResult<AdminNoteDto>> notes(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String auditStatus) {
        requireAdmin();
        int p = normalizePage(page);
        int s = normalizeSize(size);
        LambdaQueryWrapper<EduNote> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            w.and(q -> q.like(EduNote::getTitle, keyword).or().like(EduNote::getContent, keyword));
        }
        if (StringUtils.hasText(auditStatus)) {
            w.eq(EduNote::getAuditStatus, auditStatus);
        }
        // 最新在前；同秒创建时以 id 倒序兜底，保证分页顺序稳定
        w.orderByDesc(EduNote::getCreatedAt).orderByDesc(EduNote::getId);
        IPage<EduNote> result = noteMapper.selectPage(new Page<>(p, s), w);
        List<AdminNoteDto> records = new ArrayList<>();
        for (EduNote note : result.getRecords()) {
            AdminNoteDto dto = new AdminNoteDto();
            dto.setId(note.getId());
            dto.setAuthorId(note.getUserId());
            dto.setAuthorName(resolveUserName(note.getUserId()));
            dto.setTitle(note.getTitle());
            dto.setContent(note.getContent());
            dto.setVisibility(note.getVisibility());
            dto.setAuditStatus(note.getAuditStatus());
            dto.setViewCount(countNoteViews(note.getId()));
            dto.setCreatedAt(note.getCreatedAt());
            records.add(dto);
        }
        return Result.ok(PageResult.of(records, result.getTotal(), p, s));
    }

    private String resolveUserName(Long userId) {
        if (userId == null) {
            return null;
        }
        SysUser u = userMapper.selectById(userId);
        if (u == null) {
            return null;
        }
        return StringUtils.hasText(u.getNickname()) ? u.getNickname() : u.getUsername();
    }

    private long countNoteViews(Long noteId) {
        if (noteId == null) {
            return 0L;
        }
        LambdaQueryWrapper<EduUserBehavior> w = new LambdaQueryWrapper<>();
        w.eq(EduUserBehavior::getBehaviorType, "VIEW")
                .eq(EduUserBehavior::getTargetType, "NOTE")
                .eq(EduUserBehavior::getTargetId, noteId);
        return behaviorMapper.selectCount(w);
    }

    @Operation(summary = "逻辑删除笔记")
    @DeleteMapping("/notes/{id}")
    public Result<Void> deleteNote(@PathVariable Long id) {
        requireAdmin();
        EduNote note = new EduNote();
        note.setId(id);
        note.setDeleted(1);
        noteMapper.updateById(note);
        recordOperation("笔记", "删除笔记", true, "noteId=" + id);
        return Result.ok();
    }

    // ------------------------------------------------------------------ 校园圈帖子管理

    @Operation(summary = "校园圈帖子列表")
    @GetMapping("/campus-posts")
    public Result<PageResult<AdminCampusPostDto>> campusPosts(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String auditStatus) {
        requireAdmin();
        int p = normalizePage(page);
        int s = normalizeSize(size);
        LambdaQueryWrapper<CampusPost> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            w.and(q -> q.like(CampusPost::getTitle, keyword).or().like(CampusPost::getContent, keyword));
        }
        if (StringUtils.hasText(auditStatus)) {
            w.eq(CampusPost::getAuditStatus, auditStatus);
        }
        // 最新在前；同秒创建时以 id 倒序兜底，保证分页顺序稳定
        w.orderByDesc(CampusPost::getCreatedAt).orderByDesc(CampusPost::getId);
        IPage<CampusPost> result = campusPostMapper.selectPage(new Page<>(p, s), w);
        List<AdminCampusPostDto> records = new ArrayList<>();
        for (CampusPost post : result.getRecords()) {
            AdminCampusPostDto dto = new AdminCampusPostDto();
            dto.setId(post.getId());
            dto.setAuthorId(post.getUserId());
            dto.setAuthorName(resolveUserName(post.getUserId()));
            dto.setSchoolId(post.getSchoolId());
            dto.setTitle(post.getTitle());
            dto.setContent(post.getContent());
            dto.setImageUrls(parseImageUrls(post.getImageUrls()));
            dto.setVisibility(post.getVisibility());
            dto.setAuditStatus(post.getAuditStatus());
            dto.setLikeCount(post.getLikeCount());
            dto.setCommentCount(post.getCommentCount());
            dto.setCreatedAt(post.getCreatedAt());
            records.add(dto);
        }
        return Result.ok(PageResult.of(records, result.getTotal(), p, s));
    }

    private List<String> parseImageUrls(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() { });
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    @Operation(summary = "物理删除校园圈帖子并清理关联记录")
    @DeleteMapping("/campus-posts/{id}")
    public Result<Void> deleteCampusPost(@PathVariable Long id) {
        requireAdmin();
        campusPostPurgeMapper.deleteLikesByPostId(id);
        campusPostPurgeMapper.deleteCommentsByPostId(id);
        campusPostPurgeMapper.deletePostById(id);
        recordOperation("校园圈", "删除校园帖", true, "postId=" + id);
        return Result.ok();
    }

    // ------------------------------------------------------------------ 操作日志

    @Operation(summary = "操作日志列表")
    @GetMapping("/operation-logs")
    public Result<PageResult<AdminOperationLogDto>> operationLogs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String operator,
            @RequestParam(required = false) String module) {
        requireAdmin();
        int p = normalizePage(page);
        int s = normalizeSize(size);
        LambdaQueryWrapper<SysOperationLog> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(operator)) {
            w.like(SysOperationLog::getUsername, operator);
        }
        if (StringUtils.hasText(module)) {
            w.eq(SysOperationLog::getModule, module);
        }
        w.orderByDesc(SysOperationLog::getCreatedAt);
        IPage<SysOperationLog> result = operationLogMapper.selectPage(new Page<>(p, s), w);
        List<AdminOperationLogDto> records = result.getRecords().stream()
                .map(this::toOperationLogDto).collect(Collectors.toList());
        return Result.ok(PageResult.of(records, result.getTotal(), p, s));
    }

    private AdminOperationLogDto toOperationLogDto(SysOperationLog log) {
        AdminOperationLogDto dto = new AdminOperationLogDto();
        dto.setId(log.getId());
        dto.setUserId(log.getUserId());
        dto.setUsername(log.getUsername());
        dto.setModule(log.getModule());
        dto.setOperation(log.getOperation());
        dto.setSuccess(log.getSuccess());
        dto.setIp(log.getIp());
        dto.setDetail(log.getDetail());
        dto.setCreatedAt(log.getCreatedAt());
        return dto;
    }

    // ------------------------------------------------------------------ 统计总览

    @Operation(summary = "统计总览")
    @GetMapping("/statistics/overview")
    public Result<AdminOverviewDto> statisticsOverview() {
        requireAdmin();
        AdminOverviewDto dto = new AdminOverviewDto();
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime tomorrowStart = today.plusDays(1).atStartOfDay();

        dto.setUserCount(countAll(userMapper, SysUser.class));
        dto.setNoteCount(countAll(noteMapper, EduNote.class));
        dto.setCampusPostCount(countAll(campusPostMapper, CampusPost.class));

        LambdaQueryWrapper<SysUser> certifiedW = new LambdaQueryWrapper<>();
        certifiedW.eq(SysUser::getCertStatus, "CERTIFIED");
        dto.setCertifiedUserCount(userMapper.selectCount(certifiedW));

        long pendingNotes = countByStatus(noteMapper, EduNote::getAuditStatus, "PENDING");
        long pendingPosts = countByStatus(campusPostMapper, CampusPost::getAuditStatus, "PENDING");
        LambdaQueryWrapper<EduSchoolVerifyRequest> pendingVerifyW = new LambdaQueryWrapper<>();
        pendingVerifyW.eq(EduSchoolVerifyRequest::getStatus, "PENDING");
        long pendingVerifies = schoolVerifyMapper.selectCount(pendingVerifyW);
        dto.setPendingAuditCount(pendingNotes + pendingPosts + pendingVerifies);

        dto.setTodayNewUsers(countCreatedBetween(userMapper, SysUser.class, todayStart, tomorrowStart));
        dto.setTodayNewNotes(countCreatedBetween(noteMapper, EduNote.class, todayStart, tomorrowStart));
        dto.setTodayNewPosts(countCreatedBetween(campusPostMapper, CampusPost.class, todayStart, tomorrowStart));

        List<AdminOverviewDto.StatPoint> userTrend = new ArrayList<>();
        List<AdminOverviewDto.StatPoint> noteTrend = new ArrayList<>();
        List<AdminOverviewDto.StatPoint> postTrend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            LocalDateTime start = day.atStartOfDay();
            LocalDateTime end = day.plusDays(1).atStartOfDay();
            String label = day.format(DAY_FORMAT);
            userTrend.add(new AdminOverviewDto.StatPoint(label,
                    (int) countCreatedBetween(userMapper, SysUser.class, start, end)));
            noteTrend.add(new AdminOverviewDto.StatPoint(label,
                    (int) countCreatedBetween(noteMapper, EduNote.class, start, end)));
            postTrend.add(new AdminOverviewDto.StatPoint(label,
                    (int) countCreatedBetween(campusPostMapper, CampusPost.class, start, end)));
        }
        dto.setDailyTrend(userTrend);
        dto.setDailyUsers(userTrend);
        dto.setDailyNotes(noteTrend);
        dto.setDailyPosts(postTrend);
        dto.setUserTrend(userTrend);
        dto.setNoteTrend(noteTrend);
        dto.setPostTrend(postTrend);

        dto.setSchoolDistribution(buildSchoolDistribution());
        dto.setAuditDistribution(buildAuditDistribution());
        return Result.ok(dto);
    }

    /** 泛型统计用运行时类型分发到对应 Mapper，避免写 SQL。 */
    private long countAll(com.baomidou.mybatisplus.core.mapper.BaseMapper<?> mapper, Class<?> entityType) {
        if (entityType == SysUser.class) {
            return userMapper.selectCount(new LambdaQueryWrapper<SysUser>());
        }
        if (entityType == EduNote.class) {
            return noteMapper.selectCount(new LambdaQueryWrapper<EduNote>());
        }
        if (entityType == CampusPost.class) {
            return campusPostMapper.selectCount(new LambdaQueryWrapper<CampusPost>());
        }
        return 0L;
    }

    private long countCreatedBetween(com.baomidou.mybatisplus.core.mapper.BaseMapper<?> mapper,
                                     Class<?> entityType, LocalDateTime start, LocalDateTime end) {
        if (entityType == SysUser.class) {
            LambdaQueryWrapper<SysUser> w = new LambdaQueryWrapper<>();
            w.ge(SysUser::getCreatedAt, start).lt(SysUser::getCreatedAt, end);
            return userMapper.selectCount(w);
        }
        if (entityType == EduNote.class) {
            LambdaQueryWrapper<EduNote> w = new LambdaQueryWrapper<>();
            w.ge(EduNote::getCreatedAt, start).lt(EduNote::getCreatedAt, end);
            return noteMapper.selectCount(w);
        }
        if (entityType == CampusPost.class) {
            LambdaQueryWrapper<CampusPost> w = new LambdaQueryWrapper<>();
            w.ge(CampusPost::getCreatedAt, start).lt(CampusPost::getCreatedAt, end);
            return campusPostMapper.selectCount(w);
        }
        return 0L;
    }

    private <T> long countByStatus(com.baomidou.mybatisplus.core.mapper.BaseMapper<T> mapper,
                                   com.baomidou.mybatisplus.core.toolkit.support.SFunction<T, String> field,
                                   String status) {
        LambdaQueryWrapper<T> w = new LambdaQueryWrapper<>();
        w.eq(field, status);
        return mapper.selectCount(w);
    }

    private List<AdminOverviewDto.StatPoint> buildSchoolDistribution() {
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .select(SysUser::getId, SysUser::getSchoolId, SysUser::getCertSchoolId));
        // 认证用户 school_id 未回填时以 cert_school_id 兜底，不因 school_id 为空漏统计
        Map<Long, Integer> counts = new HashMap<>();
        for (SysUser u : users) {
            Long schoolId = u.getSchoolId() != null ? u.getSchoolId() : u.getCertSchoolId();
            if (schoolId == null) {
                continue;
            }
            counts.merge(schoolId, 1, Integer::sum);
        }
        List<Map.Entry<Long, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort(Comparator.<Map.Entry<Long, Integer>>comparingInt(Map.Entry::getValue).reversed());
        List<AdminOverviewDto.StatPoint> result = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : sorted.subList(0, Math.min(10, sorted.size()))) {
            String label = String.valueOf(entry.getKey());
            EduSchool school = schoolMapper.selectById(entry.getKey());
            if (school != null && StringUtils.hasText(school.getSchoolName())) {
                label = school.getSchoolName();
            }
            result.add(new AdminOverviewDto.StatPoint(label, entry.getValue(), entry.getKey()));
        }
        return result;
    }

    private List<AdminOverviewDto.StatPoint> buildAuditDistribution() {
        List<EduNote> notes = noteMapper.selectList(new LambdaQueryWrapper<EduNote>()
                .select(EduNote::getId, EduNote::getAuditStatus));
        Map<String, Integer> counts = new HashMap<>();
        for (EduNote note : notes) {
            String status = note.getAuditStatus();
            if (status == null) {
                status = "UNKNOWN";
            }
            counts.merge(status, 1, Integer::sum);
        }
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed());
        List<AdminOverviewDto.StatPoint> result = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : sorted) {
            result.add(new AdminOverviewDto.StatPoint(entry.getKey(), entry.getValue()));
        }
        return result;
    }

    // ------------------------------------------------------------------ AI 密钥管理

    @Operation(summary = "AI 密钥列表（脱敏）")
    @GetMapping("/ai-keys")
    public Result<List<AiKeyDto>> aiKeys() {
        requireAdmin();
        List<AiApiKey> keys = aiKeyMapper.selectList(new LambdaQueryWrapper<AiApiKey>()
                .orderByDesc(AiApiKey::getUpdatedAt));
        List<AiKeyDto> result = new ArrayList<>();
        for (AiApiKey key : keys) {
            AiKeyDto dto = new AiKeyDto();
            dto.setId(key.getId());
            dto.setProvider(key.getProvider());
            dto.setApiKeyMasked(maskApiKey(key.getApiKey()));
            dto.setBaseUrl(key.getBaseUrl());
            dto.setModelName(key.getModelName());
            dto.setEnabled(key.getEnabled());
            dto.setUpdatedAt(key.getUpdatedAt());
            result.add(dto);
        }
        return Result.ok(result);
    }

    /** 前 6 后 4，中间 ****；不足 10 位则全部以 * 替代，绝不返回明文。 */
    private static String maskApiKey(String apiKey) {
        if (!StringUtils.hasText(apiKey)) {
            return "";
        }
        String key = apiKey.trim();
        if (key.length() <= 10) {
            return "****";
        }
        return key.substring(0, 6) + "****" + key.substring(key.length() - 4);
    }

    @Operation(summary = "新增或按 provider 更新 AI 密钥")
    @PostMapping("/ai-keys")
    public Result<Void> saveAiKey(@RequestBody AiKeyRequest body) {
        requireAdmin();
        if (body == null || !StringUtils.hasText(body.getProvider())
                || !StringUtils.hasText(body.getApiKey())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "provider 和 apiKey 不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        LambdaQueryWrapper<AiApiKey> w = new LambdaQueryWrapper<>();
        w.eq(AiApiKey::getProvider, body.getProvider());
        AiApiKey entity = aiKeyMapper.selectOne(w);
        if (entity == null) {
            entity = new AiApiKey();
            entity.setProvider(body.getProvider());
            entity.setCreatedAt(now);
        }
        entity.setApiKey(body.getApiKey());
        entity.setBaseUrl(body.getBaseUrl());
        entity.setModelName(body.getModelName());
        entity.setEnabled(body.getEnabled() == null ? 1 : body.getEnabled());
        entity.setUpdatedAt(now);
        if (entity.getId() == null) {
            aiKeyMapper.insert(entity);
        } else {
            aiKeyMapper.updateById(entity);
        }
        recordOperation("AI密钥", "保存AI密钥", true, "provider=" + body.getProvider());
        return Result.ok();
    }

    @Operation(summary = "删除 AI 密钥")
    @DeleteMapping("/ai-keys/{id}")
    public Result<Void> deleteAiKey(@PathVariable Long id) {
        requireAdmin();
        aiKeyMapper.deleteById(id);
        recordOperation("AI密钥", "删除AI密钥", true, "id=" + id);
        return Result.ok();
    }

    /** 读取当前进程真实生效的 AI 环境变量（不回显明文密钥，仅返回掩码和来源标识）。 */
    @Operation(summary = "读取 env 中的 AI 配置（掩码）")
    @GetMapping("/ai-env")
    public Result<java.util.Map<String, Object>> aiEnv() {
        requireAdmin();
        String key = com.edushare.app.util.RuntimeEnv.get("DEEPSEEK_API_KEY");
        String base = firstNonBlankEnv(com.edushare.app.util.RuntimeEnv.get("DEEPSEEK_BASE_URL"), "https://api.deepseek.com");
        String model = firstNonBlankEnv(com.edushare.app.util.RuntimeEnv.get("AI_MODEL_NAME"), "deepseek-flash");
        String provider = firstNonBlankEnv(com.edushare.app.util.RuntimeEnv.get("AI_PROVIDER"), "deepseek");
        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("provider", provider);
        data.put("apiKeyMasked", maskApiKey(key));
        data.put("envConfigured", StringUtils.hasText(key));
        data.put("baseUrl", base);
        data.put("modelName", model);
        data.put("envNames", java.util.List.of("DEEPSEEK_API_KEY", "DEEPSEEK_BASE_URL", "AI_PROVIDER", "AI_MODEL_NAME"));
        return Result.ok(data);
    }

    private static String firstNonBlankEnv(String... values) {
        if (values == null) return null;
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) return v.trim();
        }
        return null;
    }

    /** 代理读取 C 端 AI env 状态（掩码，不返回明文） */
    @Operation(summary = "读取 C 端 AI env 状态（掩码）")
    @GetMapping("/ai-env/core")
    public Result<java.util.Map<String, Object>> coreAiEnv(@RequestHeader("Authorization") String authorization) {
        requireAdmin();
        try {
            String resp = WebClient.builder().baseUrl(coreBaseUrl).build().get()
                    .uri("/api/v1/ai/env")
                    .header("Authorization", authorization)
                    .retrieve().bodyToMono(String.class).block();
            if (resp == null) throw new BizException(ErrorCode.INTERNAL_ERROR, "C 端 AI env 服务无响应");
            JsonNode root = objectMapper.readTree(resp);
            if (root.path("code").asInt() != 200) {
                throw new BizException(ErrorCode.INTERNAL_ERROR, "读取 C 端 env 失败：" + root.path("message").asText());
            }
            return Result.ok(objectMapper.convertValue(root.path("data"), new com.fasterxml.jackson.core.type.TypeReference<java.util.Map<String, Object>>() {}));
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "读取 C 端 env 失败：" + e.getMessage());
        }
    }

    /** 代理更新 C 端 AI env 文件（明文仅经内网转发到 C 端，不写日志、不回显） */
    @Operation(summary = "更新 C 端 AI env 文件（需重启 C 端生效）")
    @PutMapping("/ai-env/core")
    public Result<java.util.Map<String, Object>> updateCoreAiEnv(
            @RequestBody java.util.Map<String, Object> body,
            @RequestHeader("Authorization") String authorization) {
        requireAdmin();
        try {
            String resp = WebClient.builder().baseUrl(coreBaseUrl).build().put()
                    .uri("/api/v1/ai/env")
                    .header("Authorization", authorization)
                    .bodyValue(body)
                    .retrieve().bodyToMono(String.class).block();
            if (resp == null) throw new BizException(ErrorCode.INTERNAL_ERROR, "C 端 AI env 服务无响应");
            JsonNode root = objectMapper.readTree(resp);
            if (root.path("code").asInt() != 200) {
                throw new BizException(ErrorCode.INTERNAL_ERROR, "更新 C 端 env 失败：" + root.path("message").asText());
            }
            recordOperation("AI密钥", "更新C端AI env配置", true, "仅记录操作，不记录密钥明文");
            return Result.ok(objectMapper.convertValue(root.path("data"), new com.fasterxml.jackson.core.type.TypeReference<java.util.Map<String, Object>>() {}));
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "更新 C 端 env 失败：" + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ AI 预审核

    @Operation(summary = "AI 预审核内容")
    @PostMapping("/ai-review")
    public Result<AiReviewResultDto> aiReview(@RequestBody AiReviewRequest body) {
        requireAdmin();
        if (body == null || body.getNoteId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "内容 ID 不能为空");
        }
        // noteId 复用为业务 ID：CAMPUS_POST 类型时按校园帖查询，其余按笔记查询
        String context;
        if (body.getType() != null && body.getType().toUpperCase().contains("CAMPUS")) {
            CampusPost post = campusPostMapper.selectById(body.getNoteId());
            if (post == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "校园帖不存在");
            }
            context = (StringUtils.hasText(post.getTitle()) ? post.getTitle() + "\n" : "")
                    + String.valueOf(post.getContent());
        } else {
            EduNote note = noteMapper.selectById(body.getNoteId());
            if (note == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "笔记不存在");
            }
            context = (StringUtils.hasText(note.getTitle())
                    ? note.getTitle() + "\n" : "") + String.valueOf(note.getContent());
        }
        if (aiProvider == null) {
            return Result.ok(new AiReviewResultDto("MANUAL_REVIEW", "AI 提供者未配置，转人工审核"));
        }
        try {
            String question = "请判断以下内容是否适合公开展示。"
                    + "仅返回 PASS（合规）、REJECT（含违法违规/辱骂/广告等）或 MANUAL_REVIEW（无法判断）三者之一，"
                    + "并在第二行给出简短理由。\n内容：\n" + context;
            String answer = aiProvider.chat(context, Collections.emptyList(), question);
            return Result.ok(parseAiDecision(answer));
        } catch (Exception e) {
            String reason = "AI 调用异常，转人工审核：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            return Result.ok(new AiReviewResultDto("MANUAL_REVIEW", reason));
        }
    }

    private AiReviewResultDto parseAiDecision(String answer) {
        if (!StringUtils.hasText(answer)) {
            return new AiReviewResultDto("MANUAL_REVIEW", "AI 未返回有效结果，转人工审核");
        }
        String text = answer.trim();
        String upper = text.toUpperCase();
        String decision;
        if (upper.contains("REJECT")) {
            decision = "REJECT";
        } else if (upper.contains("PASS")) {
            decision = "PASS";
        } else {
            decision = "MANUAL_REVIEW";
        }
        String reason;
        String[] lines = text.split("\\R", 2);
        if (lines.length > 1 && StringUtils.hasText(lines[1])) {
            reason = lines[1].trim();
        } else {
            reason = decision.equals("MANUAL_REVIEW")
                    ? "AI 结果无法判定为 PASS 或 REJECT，转人工审核"
                    : "AI 预审核结果：" + decision;
        }
        return new AiReviewResultDto(decision, reason);
    }
}
