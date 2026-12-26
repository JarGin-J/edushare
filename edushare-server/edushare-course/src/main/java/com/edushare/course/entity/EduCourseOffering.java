package com.edushare.course.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 开课实例表 edu_course_offering（某校某学期具体课程） */
@Data
@TableName("edu_course_offering")
public class EduCourseOffering {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("course_id")
    private Long courseId;
    @TableField("school_id")
    private Long schoolId;
    private String semester;
    @TableField("teacher_name")
    private String teacherName;
    @TableField("class_code")
    private String classCode;
    private String source;
    private Integer status;
    /** 学习通课程来源编号（来源标识，不等同课程主体 ID） */
    @TableField("source_course_code")
    private String sourceCourseCode;
    /** 开课实例介绍图 URL（覆盖课程主体默认图） */
    @TableField("cover_url")
    private String coverUrl;
    @TableField("created_at")
    private LocalDateTime createdAt;

    /** 课程名（来自 edu_course，非本表字段；由 Service 查询后填充给前端展示） */
    @TableField(exist = false)
    private String courseName;

    /** 当前用户是否已加入该开课实例（非表字段；列表查询时按成员关系填充） */
    @TableField(exist = false)
    private Boolean joined;
}
