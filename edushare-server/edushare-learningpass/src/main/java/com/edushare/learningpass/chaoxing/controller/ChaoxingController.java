package com.edushare.learningpass.chaoxing.controller;

import com.edushare.common.exception.ErrorCode;
import com.edushare.common.response.Result;
import com.edushare.learningpass.chaoxing.dto.ChaoxingCourseDTO;
import com.edushare.learningpass.chaoxing.dto.ChaoxingCourseResult;
import com.edushare.learningpass.chaoxing.dto.ChaoxingLoginRequest;
import com.edushare.learningpass.chaoxing.dto.ChaoxingSessionImportRequest;
import com.edushare.learningpass.chaoxing.service.ChaoxingCourseFetchService;
import com.edushare.learningpass.chaoxing.service.ChaoxingLoginService;
import com.edushare.learningpass.chaoxing.session.ChaoxingSession;
import com.edushare.learningpass.chaoxing.session.ChaoxingSessionStore;
import com.edushare.learningpass.dto.CourseImportRequest;
import com.edushare.learningpass.dto.ImportedCourseDTO;
import com.edushare.learningpass.dto.ImportResultDTO;
import com.edushare.learningpass.service.LearningPassService;
import com.edushare.security.context.LoginUserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/**
 * 学习通后端抓取接口（Cookie 会话复用 + Jsoup 解析）。
 *
 * <p>安全约定：只接收登录后的会话 Cookie（不接收账号密码），
 * 会话按智学汇用户隔离、内存保存、TTL 过期，不落库、不写日志。</p>
 *
 * <p>能力边界：当前仅实现 HAR 已证实的根目录 courselistdata 请求；
 * 文件夹内部课程的请求协议待抓包确认后补齐。</p>
 */
@Tag(name = "学习通后端抓取", description = "Cookie 会话导入、课程抓取、抓取结果导入")
@RestController
@RequestMapping("/api/v1/learningpass/chaoxing")
public class ChaoxingController {

    private final ChaoxingSessionStore sessionStore;
    private final ChaoxingCourseFetchService fetchService;
    private final LearningPassService learningPassService;
    private final ChaoxingLoginService loginService;

    public ChaoxingController(ChaoxingSessionStore sessionStore,
                              ChaoxingCourseFetchService fetchService,
                              LearningPassService learningPassService,
                              ChaoxingLoginService loginService) {
        this.sessionStore = sessionStore;
        this.fetchService = fetchService;
        this.learningPassService = learningPassService;
        this.loginService = loginService;
    }

    /** 账号密码登录（AES 加密后调学习通官方接口，成功即建立会话，可直接抓课程） */
    @Operation(summary = "学习通账号密码登录")
    @PostMapping("/login")
    public Result<Void> login(@Valid @RequestBody ChaoxingLoginRequest request) {
        loginService.login(LoginUserContext.getUserId(), request.getUsername(), request.getPassword());
        return Result.ok();
    }

    /** 导入会话 Cookie（仅 Cookie，不含账号密码） */
    @Operation(summary = "导入学习通会话 Cookie")
    @PostMapping("/session")
    public Result<Void> importSession(@Valid @RequestBody ChaoxingSessionImportRequest request) {
        Long userId = LoginUserContext.getUserId();
        ChaoxingSession session = new ChaoxingSession(request.getCookie(), request.getReferer());
        sessionStore.save(userId, session);
        return Result.ok();
    }

    /** 清除当前用户的会话 */
    @Operation(summary = "清除学习通会话")
    @DeleteMapping("/session")
    public Result<Void> clearSession() {
        sessionStore.remove(LoginUserContext.getUserId());
        return Result.ok();
    }

    /**
     * 抓取课程（返回统一 JSON：文件夹层级 + 扁平去重课程）。
     *
     * @param recursive 是否尝试文件夹遍历（协议未证实，当前仅解析 DOM 中已出现的文件夹节点）
     */
    @Operation(summary = "抓取学习通课程（根目录）")
    @GetMapping("/courses")
    public Result<ChaoxingCourseResult> fetchCourses(
            @RequestParam(defaultValue = "false") boolean recursive) {
        ChaoxingSession session = sessionStore.get(LoginUserContext.getUserId());
        ChaoxingCourseResult result = fetchService.fetchCourses(session, recursive);
        if (!result.isSuccess()) {
            return Result.fail(ErrorCode.INTERNAL_ERROR.getCode(), "学习通抓取失败，请稍后重试");
        }
        return Result.ok(result);
    }

    /**
     * 抓取并直接导入（转成现有 CourseImportRequest 走课程匹配流程）。
     * 用户可在导入结果中查看新增/已有/更新/无法匹配/已归档。
     */
    @Operation(summary = "抓取并导入课程")
    @PostMapping("/courses/import")
    public Result<ImportResultDTO> fetchAndImport(
            @RequestParam(defaultValue = "false") boolean recursive) {
        Long userId = LoginUserContext.getUserId();
        ChaoxingSession session = sessionStore.get(userId);
        ChaoxingCourseResult result = fetchService.fetchCourses(session, recursive);
        if (!result.isSuccess()) {
            return Result.fail(ErrorCode.INTERNAL_ERROR.getCode(), "学习通抓取失败，请稍后重试");
        }

        CourseImportRequest request = new CourseImportRequest();
        request.setSource("LEARNING_PASS");
        request.setCourses(toImportedCourses(result.getCourses()));
        return Result.ok(learningPassService.importCourses(userId, request));
    }

    /** 把抓取到的课程转成现有导入 DTO（课程号/班级号填到 courseCode/classCode 供匹配） */
    private List<ImportedCourseDTO> toImportedCourses(List<ChaoxingCourseDTO> courses) {
        List<ImportedCourseDTO> list = new ArrayList<>();
        if (courses == null) {
            return list;
        }
        for (ChaoxingCourseDTO c : courses) {
            ImportedCourseDTO dto = new ImportedCourseDTO();
            dto.setCourseName(c.getCourseName());
            dto.setTeacherName(c.getTeacher());
            dto.setSemester(c.getSemester());
            dto.setCourseCode(c.getCourseId());
            dto.setClassCode(c.getClazzId());
            // schoolName 不在页面字段中，留空由后端按其它维度匹配
            list.add(dto);
        }
        return list;
    }
}
