package com.edushare.learningpass.controller;

import com.edushare.common.response.Result;
import com.edushare.learningpass.dto.*;
import com.edushare.learningpass.entity.SysSyncTask;
import com.edushare.learningpass.service.LearningPassService;
import com.edushare.security.context.LoginUserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 学习通导入接口（设计文档 6.3） */
@Tag(name = "学习通导入", description = "课程信息导入与匹配")
@RestController
@RequestMapping("/api/v1/learningpass")
public class LearningPassController {

    private final LearningPassService service;

    public LearningPassController(LearningPassService service) {
        this.service = service;
    }

    @Operation(summary = "导入课程数据")
    @PostMapping("/import")
    public Result<ImportResultDTO> importCourses(@Valid @RequestBody CourseImportRequest request) {
        return Result.ok(service.importCourses(LoginUserContext.getUserId(), request));
    }

    @Operation(summary = "匹配课程（歧义返回候选）")
    @PostMapping("/match")
    public Result<List<CourseMatchDTO>> match(@Valid @RequestBody CourseImportRequest request) {
        return Result.ok(service.matchCourses(request));
    }

    @Operation(summary = "查看同步任务")
    @GetMapping("/tasks/{id}")
    public Result<SysSyncTask> task(@PathVariable Long id) {
        return Result.ok(service.getTask(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "同步历史")
    @GetMapping("/tasks")
    public Result<List<SysSyncTask>> tasks() {
        return Result.ok(service.listTasks(LoginUserContext.getUserId()));
    }
}
