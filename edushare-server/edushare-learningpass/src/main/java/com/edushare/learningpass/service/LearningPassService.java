package com.edushare.learningpass.service;

import com.edushare.learningpass.dto.CourseImportRequest;
import com.edushare.learningpass.dto.ImportResultDTO;
import com.edushare.learningpass.dto.CourseMatchDTO;
import com.edushare.learningpass.entity.SysSyncTask;
import java.util.List;

/** 学习通课程导入业务契约（FR-006~FR-013） */
public interface LearningPassService {
    /** FR-008/FR-012 导入并同步课程，区分新增/已有/更新/无法匹配/已归档 */
    ImportResultDTO importCourses(Long userId, CourseImportRequest request);
    /** FR-009/FR-011 课程匹配：唯一匹配自动加入，歧义返回候选供用户确认 */
    List<CourseMatchDTO> matchCourses(CourseImportRequest request);
    /** FR-010 用户确认后加入匹配到的开课实例 */
    void confirmAndJoin(Long userId, Long offeringId);
    /** FR-013 手动导入备用方案由 CourseService.joinCourse 承担 */
    /** GET 查看同步任务（仅任务归属者可查看） */
    SysSyncTask getTask(Long userId, Long taskId);
    /** GET 同步历史 */
    List<SysSyncTask> listTasks(Long userId);
}
