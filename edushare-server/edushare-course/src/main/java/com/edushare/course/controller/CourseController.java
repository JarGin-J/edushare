package com.edushare.course.controller;

import com.edushare.common.page.PageResult;
import com.edushare.common.response.Result;
import com.edushare.course.entity.EduCourseChapter;
import com.edushare.course.entity.EduCourseOffering;
import com.edushare.course.service.CourseService;
import com.edushare.security.context.LoginUserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 课程接口（设计文档 6.2） */
@Tag(name = "课程", description = "课程空间")
@RestController
@RequestMapping("/api/v1/courses")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @Operation(summary = "课程列表（我加入的）")
    @GetMapping
    public Result<PageResult<EduCourseOffering>> list(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        return Result.ok(courseService.listJoinedCourses(LoginUserContext.getUserId(), page, size));
    }

    @Operation(summary = "全部课程（标注是否已加入，供课程库绿点/红点区分）")
    @GetMapping("/all")
    public Result<PageResult<EduCourseOffering>> listAll(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(defaultValue = "false") Boolean onlySchool) {
        return Result.ok(courseService.listAllCourses(LoginUserContext.getUserId(), page, size, onlySchool));
    }

    @Operation(summary = "课程详情")
    @GetMapping("/{id}")
    public Result<EduCourseOffering> detail(@PathVariable Long id) {
        return Result.ok(courseService.getCourseDetail(id, LoginUserContext.getUserId()));
    }

    @Operation(summary = "课程成员统计")
    @GetMapping("/{id}/members")
    public Result<Integer> members(@PathVariable Long id) {
        return Result.ok(courseService.countMembers(id));
    }

    @Operation(summary = "课程章节")
    @GetMapping("/{id}/chapters")
    public Result<List<EduCourseChapter>> chapters(@PathVariable Long id) {
        return Result.ok(courseService.listChapters(id));
    }

    @Operation(summary = "加入课程")
    @PostMapping("/{id}/join")
    public Result<Void> join(@PathVariable Long id) {
        courseService.joinCourse(LoginUserContext.getUserId(), id, "MANUAL");
        return Result.ok();
    }

    @Operation(summary = "退出课程（不影响已入库知识）")
    @PostMapping("/{id}/leave")
    public Result<Void> leave(@PathVariable Long id) {
        courseService.leaveCourse(LoginUserContext.getUserId(), id);
        return Result.ok();
    }

    @Operation(summary = "上传开课实例介绍图（COS course_intro/ 文件夹）")
    @PostMapping("/{id}/cover")
    public Result<String> uploadOfferingCover(@PathVariable Long id,
                                              @RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        return Result.ok(courseService.uploadOfferingCover(LoginUserContext.getUserId(), id, file));
    }

    @Operation(summary = "上传课程主体介绍图（COS course_intro/ 文件夹）")
    @PostMapping("/course/{courseId}/cover")
    public Result<String> uploadCourseCover(@PathVariable Long courseId,
                                            @RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        return Result.ok(courseService.uploadCourseCover(LoginUserContext.getUserId(), courseId, file));
    }
}
