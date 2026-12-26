package com.edushare.note.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 笔记收藏表 edu_note_favorite */
@Data
@TableName("edu_note_favorite")
public class EduNoteFavorite {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("note_id") private Long noteId;
    @TableField("user_id") private Long userId;
    @TableField("created_at") private LocalDateTime createdAt;
    /** 掌握状态：NONE 未标记 / MASTERED 已掌握 / UNMASTERED 未掌握 */
    @TableField("mastered_status") private String masteredStatus;
}
