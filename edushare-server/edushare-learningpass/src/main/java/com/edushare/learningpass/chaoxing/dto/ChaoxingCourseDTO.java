package com.edushare.learningpass.chaoxing.dto;

import lombok.Data;

/**
 * 学习通课程条目（后端 Jsoup 解析结果）。
 *
 * <p>同一门课程可能有多个班级，因此不能只按课程名称去重；
 * 完整身份由 courseId + clazzId + personId 三键确定。</p>
 */
@Data
public class ChaoxingCourseDTO {

    /** 课程 ID */
    private String courseId;

    /** 教学班 ID */
    private String clazzId;

    /** 人员 ID（任课教师/账号） */
    private String personId;

    /** 课程名称 */
    private String courseName;

    /** 授课教师 */
    private String teacher;

    /** 学期 */
    private String semester;

    /** 封面图地址 */
    private String coverUrl;

    /** 课程详情地址 */
    private String courseUrl;

    /** 所属文件夹 ID（根目录为 0） */
    private String folderId;

    /** 所属文件夹名称 */
    private String folderName;
}
