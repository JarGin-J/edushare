package com.edushare.storage.controller;

import com.edushare.common.response.Result;
import com.edushare.security.context.LoginUserContext;
import com.edushare.storage.dto.StorageObjectResponse;
import com.edushare.storage.service.StorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 统一对象存储接口：用户头像、上传文件、课程介绍图片等通用文件存储。
 * 文件本体存 COS/本地，链接与元数据入库，通过 id 访问。
 */
@Tag(name = "对象存储", description = "上传/预览/下载/签名URL（本地/腾讯云 COS）")
@RestController
@RequestMapping("/api/v1/storage")
public class StorageController {

    private final StorageService storageService;

    public StorageController(StorageService storageService) {
        this.storageService = storageService;
    }

    @Operation(summary = "上传文件（bizType: avatar/course_intro/note_file/other；fileName 可选自定义文件名）")
    @PostMapping("/upload")
    public Result<StorageObjectResponse> upload(@RequestParam("file") MultipartFile file,
                                                @RequestParam(value = "bizType", required = false, defaultValue = "other") String bizType,
                                                @RequestParam(value = "fileName", required = false) String fileName) {
        return Result.ok(storageService.upload(LoginUserContext.getUserId(), file, bizType, fileName));
    }

    @Operation(summary = "查询对象信息（含访问 URL）")
    @GetMapping("/objects/{id}")
    public Result<StorageObjectResponse> get(@PathVariable Long id) {
        return Result.ok(storageService.get(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "内联预览（图片/PDF 浏览器直接显示）")
    @GetMapping("/objects/{id}/preview")
    public void preview(@PathVariable Long id, HttpServletResponse response) {
        byte[] bytes = storageService.readBytes(LoginUserContext.getUserId(), id);
        StorageObjectResponse info = storageService.get(LoginUserContext.getUserId(), id);
        String ct = info.getContentType() == null ? MediaType.APPLICATION_OCTET_STREAM_VALUE : info.getContentType();
        response.setContentType(ct);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "inline");
        try {
            response.getOutputStream().write(bytes);
        } catch (Exception e) {
            throw new RuntimeException("写出文件失败", e);
        }
    }

    @Operation(summary = "下载文件")
    @GetMapping("/objects/{id}/download")
    public void download(@PathVariable Long id, HttpServletResponse response) {
        byte[] bytes = storageService.readBytes(LoginUserContext.getUserId(), id);
        StorageObjectResponse info = storageService.get(LoginUserContext.getUserId(), id);
        String name = info.getOriginalName() == null ? "file" : info.getOriginalName();
        String ct = info.getContentType() == null ? MediaType.APPLICATION_OCTET_STREAM_VALUE : info.getContentType();
        response.setContentType(ct);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename*=UTF-8''" + URLEncoder.encode(name, StandardCharsets.UTF_8));
        try {
            response.getOutputStream().write(bytes);
        } catch (Exception e) {
            throw new RuntimeException("写出文件失败", e);
        }
    }

    @Operation(summary = "获取签名 URL（COS 私有读，指定有效期秒数）")
    @GetMapping("/objects/{id}/url")
    public Result<String> signedUrl(@PathVariable Long id,
                                    @RequestParam(value = "expireSeconds", required = false) Long expireSeconds) {
        return Result.ok(storageService.signedUrl(LoginUserContext.getUserId(), id, expireSeconds));
    }

    @Operation(summary = "按旧签名 URL 重新签发（客户端图片 403 时自动换新，无需数据库写回）")
    @GetMapping("/resign")
    public Result<String> resign(@RequestParam("url") String url,
                                 @RequestParam(value = "expireSeconds", required = false) Long expireSeconds) {
        return Result.ok(storageService.resignUrl(LoginUserContext.getUserId(), url, expireSeconds));
    }

    @Operation(summary = "公开图片匿名重签（匿名分享页/开屏图等，未登录也能自愈过期签名）")
    @GetMapping("/public-resign")
    public Result<String> publicResign(@RequestParam("url") String url,
                                       @RequestParam(value = "expireSeconds", required = false) Long expireSeconds) {
        String fresh = storageService.publicSignedUrl(url, expireSeconds);
        if (fresh == null || fresh.isBlank()) throw new com.edushare.common.exception.BizException(
                com.edushare.common.exception.ErrorCode.STORAGE_OBJECT_NOT_FOUND, "对象不存在或已删除");
        return Result.ok(fresh);
    }

    @Operation(summary = "删除对象")
    @DeleteMapping("/objects/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        storageService.delete(LoginUserContext.getUserId(), id);
        return Result.ok();
    }

    @Operation(summary = "存储引擎状态诊断")
    @GetMapping("/status")
    public Result<Map<String, Object>> status() {
        return Result.ok(storageService.status());
    }
}
