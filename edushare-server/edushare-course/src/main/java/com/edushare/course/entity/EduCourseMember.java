package com.edushare.course.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 课程成员表 edu_course_member */
@Data
@TableName("edu_course_member")
public class EduCourseMember {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("offering_id")
    private Long offeringId;
    @TableField("user_id")
    private Long userId;
    @TableField("join_source")
    private String joinSource;
    @TableField("joined_at")
    private LocalDateTime joinedAt;
    private Integer status;
}
