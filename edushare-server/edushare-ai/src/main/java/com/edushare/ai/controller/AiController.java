package com.edushare.ai.controller;

import com.edushare.ai.dto.AiDiagnosisRequest;
import com.edushare.ai.dto.AiDiagnosisResponse;
import com.edushare.ai.dto.AnalyzeResponse;
import com.edushare.ai.dto.ChatMessageDto;
import com.edushare.ai.dto.ChatSendResponse;
import com.edushare.ai.dto.ChatSessionDto;
import com.edushare.ai.dto.CourseInsight;
import com.edushare.ai.dto.CourseNoteSummaryResponse;
import com.edushare.ai.dto.NoteAnalysisResult;
import com.edushare.ai.dto.PersonalReport;
import com.edushare.ai.entity.AiAnalysisTask;
import com.edushare.ai.service.AiAnalysisService;
import com.edushare.ai.service.AiChatService;
import com.edushare.ai.service.AiContentRecordService;
import com.edushare.common.response.Result;
import com.edushare.security.context.LoginUserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** AI 接口（设计文档 6.6） */
@Tag(name = "AI 分析", description = "笔记分析 / 个人报告 / 群体分析")
@RestController
@RequestMapping("/api/v1/ai")
public class AiController {

    private final AiAnalysisService aiService;
    private final AiChatService chatService;
    private final AiContentRecordService recordService;

    public AiController(AiAnalysisService aiService, AiChatService chatService,
                        AiContentRecordService recordService) {
        this.aiService = aiService;
        this.chatService = chatService;
        this.recordService = recordService;
    }

    @Operation(summary = "发起笔记分析（异步）")
    @PostMapping("/notes/{id}/analyze")
    public Result<AnalyzeResponse> analyze(@PathVariable Long id) {
        return Result.ok(aiService.submitAnalyze(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "查询分析任务状态")
    @GetMapping("/tasks/{id}")
    public Result<AiAnalysisTask> task(@PathVariable Long id) {
        return Result.ok(aiService.getTask(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "获取笔记分析结果")
    @GetMapping("/notes/{id}/result")
    public Result<NoteAnalysisResult> result(@PathVariable Long id) {
        return Result.ok(aiService.getNoteResult(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "个人学习报告")
    @GetMapping("/personal/report")
    public Result<PersonalReport> personalReport() {
        return Result.ok(aiService.getPersonalReport(LoginUserContext.getUserId()));
    }

    @Operation(summary = "课程群体分析")
    @GetMapping("/courses/{id}/insight")
    public Result<CourseInsight> insight(@PathVariable Long id) {
        return Result.ok(aiService.getCourseInsight(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "课程笔记AI一键总结")
    @PostMapping("/courses/{id}/notes/summary")
    public Result<CourseNoteSummaryResponse> courseNoteSummary(@PathVariable Long id) {
        return Result.ok(aiService.summarizeCourseNotes(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "按需生成 AI 学习诊断")
    @PostMapping("/report/diagnosis")
    public Result<AiDiagnosisResponse> diagnosis(@RequestBody AiDiagnosisRequest request) {
        return Result.ok(aiService.generateDiagnosis(LoginUserContext.getUserId(), request));
    }

    // ---------------- AI 学习问答（阶段七） ----------------

    @Operation(summary = "问答会话列表")
    @GetMapping("/chat/sessions")
    public Result<List<ChatSessionDto>> chatSessions() {
        return Result.ok(chatService.listSessions(LoginUserContext.getUserId()));
    }

    @Operation(summary = "创建或复用问答会话")
    @PostMapping("/chat/sessions")
    public Result<ChatSessionDto> openChatSession(
            @RequestParam(required = false) String contextType,
            @RequestParam(required = false) Long contextId,
            @RequestParam(required = false) String title) {
        return Result.ok(chatService.openSession(LoginUserContext.getUserId(), contextType, contextId, title));
    }

    @Operation(summary = "会话消息列表")
    @GetMapping("/chat/sessions/{id}/messages")
    public Result<List<ChatMessageDto>> chatMessages(@PathVariable Long id) {
        return Result.ok(chatService.listMessages(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "发送问答")
    @PostMapping("/chat/sessions/{id}/send")
    public Result<ChatSendResponse> chatSend(@PathVariable Long id, @RequestParam String question) {
        return Result.ok(chatService.send(LoginUserContext.getUserId(), id, question));
    }

    @Operation(summary = "删除问答会话")
    @DeleteMapping("/chat/sessions/{id}")
    public Result<Void> deleteChatSession(@PathVariable Long id) {
        chatService.deleteSession(LoginUserContext.getUserId(), id);
        return Result.ok();
    }

    @Operation(summary = "AI生成内容归纳")
    @GetMapping("/content/record/summary")
    public Result<java.util.Map<String,Object>> aiContentSummary() {
        return Result.ok(recordService.summary(LoginUserContext.getUserId()));
    }
}
