package com.edushare.learningpass.dto;

import lombok.Data;

/** 课程匹配候选（歧义时返回列表供用户确认） */
@Data
public class CourseMatchDTO {
    private Long offeringId;
    private String courseName;
    private String teacherName;
    private String schoolName;
    private String semester;
    private String classCode;
    /** 匹配类型：UNIQUE / AMBIGUOUS / NONE / ARCHIVED */
    private String matchType;
}
