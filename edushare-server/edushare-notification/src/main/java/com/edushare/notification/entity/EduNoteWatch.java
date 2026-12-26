package com.edushare.notification.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 笔记插眼（评论订阅）表 edu_note_watch。插眼后该笔记有新评论会生成站内提醒。 */
@Data
@TableName("edu_note_watch")
public class EduNoteWatch {
    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("note_id")
    private Long noteId;
    @TableField("user_id")
    private Long userId;
    @TableField("created_at")
    private LocalDateTime createdAt;
}
