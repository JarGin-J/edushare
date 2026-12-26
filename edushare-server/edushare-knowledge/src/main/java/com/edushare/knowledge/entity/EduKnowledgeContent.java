package com.edushare.knowledge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 长期知识内容表 edu_knowledge_content（不因学期/归档/退课自动删除） */
@Data
@TableName("edu_knowledge_content")
public class EduKnowledgeContent {
    @TableId(type = IdType.AUTO) private Long id;
    private String title;
    private String content;
    @TableField("source_note_id") private Long sourceNoteId;
    @TableField("source_file_id") private Long sourceFileId;
    @TableField("contributor_id") private Long contributorId;
    @TableField("course_id") private Long courseId;
    @TableField("offering_id") private Long offeringId;
    @TableField("chapter_id") private Long chapterId;
    @TableField("knowledge_point_id") private Long knowledgePointId;
    @TableField("file_type") private String fileType;
    @TableField("audit_status") private String auditStatus;
    /** ACTIVE / FROZEN / REMOVED */
    private String status;
    /** 知识库全局置顶：0 否 / 1 是 */
    @TableField("pin_global") private Integer pinGlobal;
    /** 课程内置顶：0 否 / 1 是 */
    @TableField("pin_course") private Integer pinCourse;
    private Integer version;
    @TableField("created_at") private LocalDateTime createdAt;
    @TableField("updated_at") private LocalDateTime updatedAt;
    /** 课程名称（非表字段，检索时填充，供前端按课程分组展示） */
    @TableField(exist = false) private String courseName;
}
