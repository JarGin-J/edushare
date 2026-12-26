package com.edushare.knowledge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 知识内容版本历史表 edu_knowledge_content_version */
@Data
@TableName("edu_knowledge_content_version")
public class EduKnowledgeContentVersion {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("content_id") private Long contentId;
    /** 内容版本号 */
    private Integer version;
    private String title;
    @TableField("content_snapshot") private String contentSnapshot;
    @TableField("source_note_version") private Integer sourceNoteVersion;
    @TableField("created_at") private LocalDateTime createdAt;
}
