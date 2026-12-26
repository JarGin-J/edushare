package com.edushare.file.controller;

import com.edushare.common.response.Result;
import com.edushare.file.dto.FileInfoResponse;
import com.edushare.file.service.FileService;
import com.edushare.security.context.LoginUserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 文件接口（设计文档 6.5） */
@Tag(name = "文件", description = "上传 / 下载")
@RestController
@RequestMapping("/api/v1/files")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @Operation(summary = "上传文件")
    @PostMapping("/upload")
    public Result<FileInfoResponse> upload(@RequestParam("file") MultipartFile file) {
        return Result.ok(fileService.upload(LoginUserContext.getUserId(), file));
    }

    @Operation(summary = "文件信息")
    @GetMapping("/{id}")
    public Result<FileInfoResponse> info(@PathVariable Long id) {
        return Result.ok(fileService.getFile(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "下载文件")
    @GetMapping("/{id}/download")
    public void download(@PathVariable Long id, HttpServletResponse response) throws IOException {
        String path = fileService.resolveDownloadPath(LoginUserContext.getUserId(), id);
        Path file = Path.of(path);
        response.setContentType("application/octet-stream");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + file.getFileName() + "\"");
        Files.copy(file, response.getOutputStream());
    }

    @Operation(summary = "内联预览（App 内嵌文档查看器用）")
    @GetMapping("/{id}/preview")
    public void preview(@PathVariable Long id, HttpServletResponse response) throws IOException {
        String path = fileService.resolveDownloadPath(LoginUserContext.getUserId(), id);
        Path file = Path.of(path);
        String name = file.getFileName().toString().toLowerCase();
        String type;
        if (name.endsWith(".pdf")) type = "application/pdf";
        else if (name.endsWith(".png")) type = "image/png";
        else if (name.endsWith(".jpg") || name.endsWith(".jpeg")) type = "image/jpeg";
        else if (name.endsWith(".docx")) type = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        else if (name.endsWith(".pptx")) type = "application/vnd.openxmlformats-officedocument.presentationml.presentation";
        else type = "application/octet-stream";
        response.setContentType(type);
        response.setHeader("Content-Disposition", "inline");
        response.setContentLengthLong(Files.size(file));
        Files.copy(file, response.getOutputStream());
    }

    @Operation(summary = "删除文件")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        fileService.delete(LoginUserContext.getUserId(), id);
        return Result.ok();
    }
}
