package com.edushare.app.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.app.controller.dto.AdminUserDto;
import com.edushare.app.controller.dto.CreateAdminRequest;
import com.edushare.app.controller.dto.SendSystemMessageRequest;
import com.edushare.app.controller.dto.UpdateAuditStatusRequest;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.response.Result;
import com.edushare.note.entity.EduNote;
import com.edushare.note.mapper.EduNoteMapper;
import com.edushare.note.service.ContentReviewQueueService;
import com.edushare.notification.push.SystemNotificationPublisher;
import com.edushare.security.context.LoginUserContext;
import com.edushare.system.entity.SysOperationLog;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysOperationLogMapper;
import com.edushare.system.mapper.SysUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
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
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * B 端管理扩展：管理员账号管理、笔记审核状态手动修改、系统消息推送。
 * 与 AdminController 共用 /api/v1/admin 前缀，拆成独立类避免单类过大。
 * 所有敏感操作写入 sys_operation_log。
 */
@Tag(name = "B端管理扩展", description = "管理员账号/笔记审核/系统消息推送")
@RestController
@RequestMapping("/api/v1/admin")
public class AdminManagementController {

    private static final Logger log = LoggerFactory.getLogger(AdminManagementController.class);

    private final SysUserMapper userMapper;
    private final EduNoteMapper noteMapper;
    private final SysOperationLogMapper operationLogMapper;
    private final ContentReviewQueueService reviewQueueService;
    private final SystemNotificationPublisher notificationPublisher;
    private final PasswordEncoder passwordEncoder;

    public AdminManagementController(SysUserMapper userMapper,
                                     EduNoteMapper noteMapper,
                                     SysOperationLogMapper operationLogMapper,
                                     ContentReviewQueueService reviewQueueService,
                                     SystemNotificationPublisher notificationPublisher,
                                     PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.noteMapper = noteMapper;
        this.operationLogMapper = operationLogMapper;
        this.reviewQueueService = reviewQueueService;
        this.notificationPublisher = notificationPublisher;
        this.passwordEncoder = passwordEncoder;
    }

    private SysUser requireAdmin() {
        Long userId = LoginUserContext.getUserId();
        if (userId == null) throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可访问");
        SysUser user = userMapper.selectById(userId);
        if (user == null || !"ADMIN".equals(user.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可访问");
        }
        return user;
    }

    /** 记录操作日志，日志失败不影响主业务。 */
    private void record(SysUser admin, String module, String operation, boolean success, String detail) {
        try {
            SysOperationLog entry = new SysOperationLog();
            entry.setUserId(admin == null ? null : admin.getId());
            entry.setUsername(admin == null ? null : admin.getUsername());
            entry.setModule(module);
            entry.setOperation(operation);
            entry.setSuccess(success ? 1 : 0);
            entry.setDetail(detail);
            entry.setCreatedAt(LocalDateTime.now());
            operationLogMapper.insert(entry);
        } catch (Exception e) {
            log.warn("操作日志写入失败: {}", e.getMessage());
        }
    }

    // ------------------------------------------------------------------ 管理员账号管理

    @Operation(summary = "管理员账号列表")
    @GetMapping("/admins")
    public Result<List<AdminUserDto>> admins() {
        requireAdmin();
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getRole, "ADMIN")
                .eq(SysUser::getDeleted, 0)
                .orderByDesc(SysUser::getCreatedAt));
        List<AdminUserDto> result = users.stream().map(u -> {
            AdminUserDto dto = new AdminUserDto();
            dto.setId(u.getId());
            dto.setUsername(u.getUsername());
            dto.setNickname(u.getNickname());
            dto.setAvatar(u.getAvatar());
            dto.setRole(u.getRole());
            dto.setStatus(u.getStatus());
            dto.setCreatedAt(u.getCreatedAt());
            return dto;
        }).collect(Collectors.toList());
        return Result.ok(result);
    }

    @Operation(summary = "新增管理员账号")
    @PostMapping("/admins")
    public Result<Long> createAdmin(@RequestBody CreateAdminRequest body) {
        SysUser admin = requireAdmin();
        if (body == null || !StringUtils.hasText(body.getUsername())
                || !StringUtils.hasText(body.getPassword())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "用户名与初始密码不能为空");
        }
        String username = body.getUsername().trim();
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username).eq(SysUser::getDeleted, 0));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.CONFLICT, "用户名已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setNickname(StringUtils.hasText(body.getNickname()) ? body.getNickname().trim() : username);
        user.setPassword(passwordEncoder.encode(body.getPassword()));
        user.setRole("ADMIN");
        user.setStatus(1);
        user.setDeleted(0);
        user.setCertStatus("UNVERIFIED");
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.insert(user);
        record(admin, "管理员", "新增管理员", true, "username=" + username);
        return Result.ok(user.getId());
    }

    @Operation(summary = "删除管理员账号")
    @DeleteMapping("/admins/{id}")
    public Result<Void> deleteAdmin(@PathVariable Long id) {
        SysUser admin = requireAdmin();
        if (admin.getId().equals(id)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不能删除自己");
        }
        SysUser target = userMapper.selectById(id);
        if (target == null || !"ADMIN".equals(target.getRole()) || (target.getDeleted() != null && target.getDeleted() == 1)) {
            throw new BizException(ErrorCode.NOT_FOUND, "管理员不存在");
        }
        SysUser upd = new SysUser();
        upd.setId(id);
        upd.setDeleted(1);
        userMapper.updateById(upd);
        record(admin, "管理员", "删除管理员", true, "id=" + id + ",username=" + target.getUsername());
        return Result.ok();
    }

    // ------------------------------------------------------------------ 笔记审核状态手动修改

    @Operation(summary = "手动修改笔记审核状态")
    @PutMapping("/notes/{id}/audit-status")
    public Result<Void> updateNoteAuditStatus(@PathVariable Long id,
                                              @RequestBody UpdateAuditStatusRequest body) {
        SysUser admin = requireAdmin();
        if (body == null || !StringUtils.hasText(body.getAuditStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "审核状态不能为空");
        }
        String status = body.getAuditStatus().trim().toUpperCase();
        if (!"PENDING".equals(status) && !"APPROVED".equals(status) && !"REJECTED".equals(status)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "审核状态必须为 PENDING / APPROVED / REJECTED");
        }
        EduNote note = noteMapper.selectById(id);
        if (note == null) throw new BizException(ErrorCode.NOT_FOUND, "笔记不存在");
        EduNote upd = new EduNote();
        upd.setId(id);
        upd.setAuditStatus(status);
        noteMapper.updateById(upd);
        if (!"PENDING".equals(status)) {
            reviewQueueService.remove("NOTE_SHARE", id);
        }
        record(admin, "笔记", "修改审核状态", true,
                "noteId=" + id + ",status=" + status + ",reason=" + body.getReason());
        return Result.ok();
    }

    // ------------------------------------------------------------------ 系统消息推送

    @Operation(summary = "发送系统消息推送")
    @PostMapping("/notifications/system")
    public Result<Integer> sendSystemMessage(@RequestBody SendSystemMessageRequest body) {
        SysUser admin = requireAdmin();
        if (body == null || !StringUtils.hasText(body.getContent())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "消息内容不能为空");
        }
        String content = body.getContent().trim();
        List<Long> targets = new ArrayList<>();
        if (body.getUserId() != null) {
            SysUser target = userMapper.selectById(body.getUserId());
            if (target == null || (target.getDeleted() != null && target.getDeleted() == 1)) {
                throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
            }
            targets.add(body.getUserId());
        } else {
            List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getStatus, 1).eq(SysUser::getDeleted, 0));
            targets = users.stream().map(SysUser::getId).collect(Collectors.toList());
        }
        for (Long userId : targets) {
            notificationPublisher.publish(userId, content, admin.getId(), admin.getUsername());
        }
        record(admin, "系统消息", "发送系统消息", true,
                "targets=" + targets.size() + ",content=" + content);
        return Result.ok(targets.size());
    }
}
