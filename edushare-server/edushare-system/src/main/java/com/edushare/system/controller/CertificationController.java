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

/** 学校认证接口：学信网学籍报告 OCR 识别 → 提交 → 查询状态（B 端管理端点已迁移至独立 edushare-admin-server） */
@Tag(name = "学校认证", description = "学籍报告 OCR 识别 / 提交认证 / 查询状态")
@RestController
@RequestMapping("/api/v1/certification")
public class CertificationController {

    private final CertificationService service;

    public CertificationController(CertificationService service) {
        this.service = service;
    }

    @Operation(summary = "OCR 识别学籍报告（仅预览，不落库）")
    @PostMapping("/recognize")
    public Result<CertRecognizeResult> recognize(@Valid @RequestBody CertRecognizeRequest request) {
        return Result.ok(service.recognize(LoginUserContext.getUserId(), request));
    }

    @Operation(summary = "提交学校认证（进入待审核）")
    @PostMapping("/submit")
    public Result<Void> submit(@Valid @RequestBody CertSubmitRequest request) {
        service.submit(LoginUserContext.getUserId(), request);
        return Result.ok();
    }

    @Operation(summary = "查询我的认证状态")
    @GetMapping("/status")
    public Result<CertStatusResponse> status() {
        return Result.ok(service.status(LoginUserContext.getUserId()));
    }

    @Operation(summary = "全部学校列表（OCR 匹配不到时供用户选择）")
    @GetMapping("/schools")
    public Result<List<SchoolCandidate>> schools() {
        return Result.ok(service.schools());
    }
}
