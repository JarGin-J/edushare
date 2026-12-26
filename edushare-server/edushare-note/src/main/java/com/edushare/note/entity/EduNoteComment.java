package com.edushare.note.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 笔记评论表 edu_note_comment */
@Data
@TableName("edu_note_comment")
public class EduNoteComment {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("note_id") private Long noteId;
    @TableField("user_id") private Long userId;
    @TableField("parent_id") private Long parentId;
    private String content;
    /** 评论图片 URL（webp 小文件） */
    private String imageUrl;
    private Integer deleted;
    @TableField("created_at") private LocalDateTime createdAt;
    /** 评论作者昵称（瞬态，service 批量回填，不落库） */
    @TableField(exist = false) private String authorNickname;
    /** 评论作者头像（瞬态，service 批量回填，不落库） */
    @TableField(exist = false) private String authorAvatar;
}
