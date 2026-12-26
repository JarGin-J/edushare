package com.edushare.learningpass.dto;

import lombok.Data;

/** 学习通页面提取的单门课程元数据；字段允许为空（设计文档 3.4） */
@Data
public class ImportedCourseDTO {
    private String courseName;
    private String teacherName;
    private String schoolName;
    private String semester;
    private String courseCode;
    private String classCode;
}
