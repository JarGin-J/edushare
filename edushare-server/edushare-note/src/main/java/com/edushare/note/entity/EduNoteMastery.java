package com.edushare.note.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 用户学习掌握记录表 edu_note_mastery（独立于收藏） */
@Data
@TableName("edu_note_mastery")
public class EduNoteMastery {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("user_id") private Long userId;
    @TableField("note_id") private Long noteId;
    /** 知识点 ID（0 表示笔记整体掌握，非具体知识点） */
    @TableField("knowledge_point_id") private Long knowledgePointId = 0L;
    /** 掌握程度：UNSTUDIED/LEARNING/BASIC/MASTERED/DOUBT */
    @TableField("mastery_level") private String masteryLevel;
    @TableField("updated_at") private LocalDateTime updatedAt;
}
