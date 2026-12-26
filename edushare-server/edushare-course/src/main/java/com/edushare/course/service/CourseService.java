package com.edushare.course.service;

import com.edushare.common.page.PageResult;
import com.edushare.course.entity.EduCourseChapter;
import com.edushare.course.entity.EduCourseOffering;

import java.util.List;

/** 课程空间业务契约（FR-014~FR-018） */
public interface CourseService {
    /** FR-014 已加入课程列表（分页） */
    PageResult<EduCourseOffering> listJoinedCourses(Long userId, Integer page, Integer size);
    /** 全部开课实例（分页，标注当前用户是否已加入），供课程库区分绿点/红点；onlySchool=true 仅本校 */
    PageResult<EduCourseOffering> listAllCourses(Long userId, Integer page, Integer size, Boolean onlySchool);
    /** FR-015 课程详情 */
    EduCourseOffering getCourseDetail(Long offeringId, Long userId);
    /** FR-016 课程章节 */
    List<EduCourseChapter> listChapters(Long offeringId);
    /** 课程成员数 */
    int countMembers(Long offeringId);
    /** FR-010 加入课程 */
    void joinCourse(Long userId, Long offeringId, String joinSource);
    /** 退出课程（仅改成员关系，不影响已入库知识内容） */
    void leaveCourse(Long userId, Long offeringId);
    /** 校验课程成员关系，无权时抛 NOT_COURSE_MEMBER */
    void assertMember(Long userId, Long offeringId);
    /** 上传课程主体介绍图（bizType=course_intro），返回 URL 并写入 edu_course.cover_url */
    String uploadCourseCover(Long userId, Long courseId, org.springframework.web.multipart.MultipartFile file);
    /** 上传开课实例介绍图（bizType=course_intro），返回 URL 并写入 edu_course_offering.cover_url */
    String uploadOfferingCover(Long userId, Long offeringId, org.springframework.web.multipart.MultipartFile file);
}
