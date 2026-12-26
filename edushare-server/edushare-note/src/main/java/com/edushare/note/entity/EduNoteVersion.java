package com.edushare.note.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 笔记版本表 edu_note_version */
@Data
@TableName("edu_note_version")
public class EduNoteVersion {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("note_id") private Long noteId;
    private Integer version;
    @TableField("content_snapshot") private String contentSnapshot;
    @TableField("created_at") private LocalDateTime createdAt;
}
