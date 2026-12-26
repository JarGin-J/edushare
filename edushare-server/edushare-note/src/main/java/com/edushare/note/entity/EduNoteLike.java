package com.edushare.note.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 笔记点赞表 edu_note_like */
@Data
@TableName("edu_note_like")
public class EduNoteLike {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("note_id") private Long noteId;
    @TableField("user_id") private Long userId;
    @TableField("created_at") private LocalDateTime createdAt;
}
