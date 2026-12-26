package com.edushare.note.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

/** 笔记表 edu_note */
@Data
@TableName(value = "edu_note", autoResultMap = true)
public class EduNote {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("offering_id") private Long offeringId;
    /** 归属类型：COURSE 课程笔记 / OTHER 其它（V6 架构：支持非课程笔记） */
    @TableField("scope_type") private String scopeType = "COURSE";
    /** 课程主体 ID（课程笔记冗余归属，跨教师/跨学期检索同一门课） */
    @TableField("course_id") private Long courseId;
    @TableField("user_id") private Long userId;
    private String title;
    private String content;
    /** 话题/标签列表（JacksonTypeHandler 自动存为 JSON 数组） */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> topics;
    /** PRIVATE / SHARED */
    private String visibility;
    @TableField("audit_status") private String auditStatus;
    @TableField("knowledge_status") private String knowledgeStatus;
    @TableField("current_version") private Integer currentVersion;
    private Integer deleted;
    @TableField("created_at") private LocalDateTime createdAt;
    @TableField("updated_at") private LocalDateTime updatedAt;

    /** 以下为互动派生字段，不对应 edu_note 表列，由 Service 查询时填充后返回给前端 */
    @TableField(exist = false) private Boolean liked = false;
    @TableField(exist = false) private Long likeCount = 0L;
    /** 以下为作者信息派生字段，不对应 edu_note 表列，由 Service 批量填充后返回给前端 */
    @TableField(exist = false) private String authorAvatar;
    @TableField(exist = false) private String authorNickname;
}
