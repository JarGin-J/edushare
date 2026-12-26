package com.edushare.knowledge.controller;

import com.edushare.common.page.PageResult;
import com.edushare.common.response.Result;
import com.edushare.knowledge.dto.KnowledgeQueryRequest;
import com.edushare.knowledge.entity.EduKnowledgeContent;
import com.edushare.knowledge.service.KnowledgeService;
import com.edushare.security.context.LoginUserContext;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 知识库接口（设计文档 6.7） */
@Tag(name = "长期知识库", description = "检索 / 知识点 / 关联")
@RestController
@RequestMapping("/api/v1/knowledge")
public class KnowledgeController {

    private final KnowledgeService knowledgeService;
    private final SysUserMapper userMapper;

    public KnowledgeController(KnowledgeService knowledgeService, SysUserMapper userMapper) {
        this.knowledgeService = knowledgeService;
        this.userMapper = userMapper;
    }

    @Operation(summary = "知识检索（跨学期/分类）")
    @GetMapping("/search")
    public Result<PageResult<EduKnowledgeContent>> search(KnowledgeQueryRequest request) {
        return Result.ok(knowledgeService.search(request));
    }

    @Operation(summary = "知识详情")
    @GetMapping("/{id}")
    public Result<EduKnowledgeContent> detail(@PathVariable Long id) {
        return Result.ok(knowledgeService.getDetail(id));
    }

    @Operation(summary = "合规内容入库（FR-048，仅管理员；自动入库走审核事件监听器）")
    @PostMapping("/ingest")
    public Result<EduKnowledgeContent> ingest(@RequestParam Long noteId) {
        // 安全修复：手动入库仅管理员可调用；正常自动入库走 NoteApprovedIngestListener 内部调用
        requireAdmin();
        return Result.ok(knowledgeService.ingestFromNote(noteId));
    }

    @Operation(summary = "内容合规处置：FREEZE / UNFREEZE / REMOVE（FR-054，仅管理员）")
    @PostMapping("/{id}/dispose")
    public Result<Void> dispose(@PathVariable Long id, @RequestParam String action) {
        knowledgeService.dispose(LoginUserContext.getUserId(), id, action);
        return Result.ok();
    }

    /** HTTP 入口的管理员校验（内部服务调用不走这里） */
    private void requireAdmin() {
        Long uid = LoginUserContext.getUserId();
        if (uid == null) {
            throw new com.edushare.common.exception.BizException(
                    com.edushare.common.exception.ErrorCode.UNAUTHORIZED);
        }
        SysUser user = userMapper.selectById(uid);
        if (user == null || !"ADMIN".equals(user.getRole())) {
            throw new com.edushare.common.exception.BizException(
                    com.edushare.common.exception.ErrorCode.FORBIDDEN, "仅管理员可操作");
        }
    }

    @Operation(summary = "知识点列表")
    @GetMapping("/points")
    public Result<List<com.edushare.course.entity.EduKnowledgePoint>> points(
            @RequestParam(required = false) Long courseId) {
        return Result.ok(knowledgeService.listKnowledgePoints(courseId));
    }

    @Operation(summary = "关联知识")
    @GetMapping("/points/{id}/related")
    public Result<List<EduKnowledgeContent>> related(@PathVariable Long id) {
        return Result.ok(knowledgeService.listRelated(id));
    }

    @Operation(summary = "课程知识库")
    @GetMapping("/courses/{id}")
    public Result<PageResult<EduKnowledgeContent>> courseKnowledge(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        KnowledgeQueryRequest q = new KnowledgeQueryRequest();
        q.setCourseId(id);
        q.setPage(page);
        q.setSize(size);
        return Result.ok(knowledgeService.search(q));
    }
}
