package com.edushare.course.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 知识点表 edu_knowledge_point */
@Data
@TableName("edu_knowledge_point")
public class EduKnowledgePoint {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("course_id")
    private Long courseId;
    @TableField("parent_id")
    private Long parentId;
    @TableField("knowledge_name")
    private String knowledgeName;
    private String description;
    @TableField("created_at")
    private LocalDateTime createdAt;
}
