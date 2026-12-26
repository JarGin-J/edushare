package com.edushare.note.controller;

import com.edushare.common.response.Result;
import com.edushare.note.dto.AuditRequest;
import com.edushare.note.entity.SysAuditRecord;
import com.edushare.note.service.AuditService;
import com.edushare.security.context.LoginUserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 内容审核接口（笔记分享）。
 * 三种来源由请求 source 指定：MANUAL（需 ADMIN）/ SYSTEM / AI（内部能力）。
 */
@Tag(name = "审核", description = "笔记分享审核（人工/系统/AI）")
@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @Operation(summary = "审核笔记分享（仅管理员人工审核；PENDING → APPROVED/REJECTED）")
    @PostMapping("/notes")
    public Result<Void> auditNote(@Valid @RequestBody AuditRequest request) {
        // 安全修复：HTTP 入口只允许 MANUAL 人工审核，忽略客户端传入的 source，
        // 杜绝普通用户伪造 SYSTEM/AI 来源绕过 ADMIN 权限校验。SYSTEM/AI 仅供内部服务直调。
        request.setSource("MANUAL");
        auditService.auditNote(LoginUserContext.getUserId(), request);
        return Result.ok();
    }

    @Operation(summary = "查询笔记审核记录（仅管理员）")
    @GetMapping("/notes/{noteId}/records")
    public Result<List<SysAuditRecord>> records(@PathVariable Long noteId) {
        return Result.ok(auditService.listRecords(LoginUserContext.getUserId(), noteId));
    }
}
