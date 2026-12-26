package com.edushare.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 学校表 edu_school */
@Data
@TableName("edu_school")
public class EduSchool {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("school_name")
    private String schoolName;
    @TableField("school_code")
    private String schoolCode;
    @TableField("created_at")
    private LocalDateTime createdAt;
}
