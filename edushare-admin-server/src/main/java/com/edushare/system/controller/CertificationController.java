package com.edushare.system.controller;

import com.edushare.common.response.Result;
import com.edushare.security.context.LoginUserContext;
import com.edushare.system.dto.*;
import com.edushare.system.service.CertificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 学校认证管理接口（B 端独立工程）：仅保留管理员审核端点；用户端 OCR/提交功能保留在 C 端工程。 */
@Tag(name = "学校认证管理", description = "B 端管理员审核认证 / 新学校核验")
@RestController
@RequestMapping("/api/v1/certification")
public class CertificationController {

    private final CertificationService service;

    public CertificationController(CertificationService service) {
        this.service = service;
    }

    @Operation(summary = "管理员：审核认证")
    @PostMapping("/audit")
    public Result<Void> audit(@Valid @RequestBody CertAuditRequest request) {
        service.audit(LoginUserContext.getUserId(), request);
        return Result.ok();
    }

    @Operation(summary = "管理员：待审核列表")
    @GetMapping("/pending")
    public Result<List<CertStatusResponse>> pending() {
        return Result.ok(service.pendingList(LoginUserContext.getUserId()));
    }

    @Operation(summary = "管理员：待审核学校认证明细（含姓名、学校、学信网截图）")
    @GetMapping("/pending-details")
    public Result<List<java.util.Map<String, Object>>> pendingDetails() {
        return Result.ok(service.pendingDetails(LoginUserContext.getUserId()));
    }

    @Operation(summary = "全部学校列表（OCR 匹配不到时供用户选择）")
    @GetMapping("/schools")
    public Result<List<SchoolCandidate>> schools() {
        return Result.ok(service.schools());
    }

    @Operation(summary = "管理员：新学校待核验申请列表")
    @GetMapping("/school-verifies/pending")
    public Result<List<SchoolVerifyRequestDTO>> pendingSchoolVerifies() {
        return Result.ok(service.pendingSchoolVerifies(LoginUserContext.getUserId()));
    }

    @Operation(summary = "管理员：审核新学校核验申请（通过则创建学校）")
    @PostMapping("/school-verifies/audit")
    public Result<Void> auditSchoolVerify(@Valid @RequestBody SchoolVerifyAuditRequest request) {
        service.auditSchoolVerify(LoginUserContext.getUserId(), request);
        return Result.ok();
    }
}
