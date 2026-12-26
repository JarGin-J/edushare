package com.edushare.ocr.controller;

import com.edushare.common.response.Result;
import com.edushare.ocr.dto.OcrRequest;
import com.edushare.ocr.dto.OcrResult;
import com.edushare.ocr.service.OcrService;
import com.edushare.security.context.LoginUserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * OCR 图片文字识别接口。
 * 支持本地 Tess4J 模型与大模型视觉 API 双通道，策略由配置或请求参数指定。
 */
@Tag(name = "OCR 识别", description = "图片文字识别：本地模型 / 大模型 API / 自动降级")
@RestController
@RequestMapping("/api/v1/ocr")
public class OcrController {

    private final OcrService ocrService;

    public OcrController(OcrService ocrService) {
        this.ocrService = ocrService;
    }

    @Operation(summary = "识别图片文字")
    @PostMapping("/recognize")
    public Result<OcrResult> recognize(@Valid @RequestBody OcrRequest request) {
        return Result.ok(ocrService.recognize(LoginUserContext.getUserId(), request));
    }

    @Operation(summary = "OCR 引擎状态（本地模型/训练数据/API 可用性诊断）")
    @GetMapping("/status")
    public Result<Map<String, Object>> status() {
        return Result.ok(ocrService.status());
    }
}
