package com.edushare.course.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 课程主体表 edu_course（一门通用课程） */
@Data
@TableName("edu_course")
public class EduCourse {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("course_name")
    private String courseName;
    @TableField("course_code")
    private String courseCode;
    /** 课程主体归属学校 ID（NULL 表示通用/未指定） */
    @TableField("school_id")
    private Long schoolId;
    /** 课程来源平台：LEARNING_PASS / MANUAL */
    @TableField("source_platform")
    private String sourcePlatform;
    /** 来源平台的课程原始 ID（学习通 courseId） */
    @TableField("source_course_code")
    private String sourceCourseCode;
    private String description;
    /** 课程介绍图 URL（对象存储） */
    private String coverUrl;
    @TableField("created_at")
    private LocalDateTime createdAt;
}
