package com.edushare.notification.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 站内消息表 edu_notification（与 C 端共用同库同表）。 */
@Data
@TableName("edu_notification")
public class EduNotification {
    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("user_id")
    private Long userId;
    @TableField("note_id")
    private Long noteId;
    @TableField("comment_id")
    private Long commentId;
    @TableField("actor_id")
    private Long actorId;
    @TableField("comment_content")
    private String commentContent;
    private String type;
    @TableField("is_read")
    private Integer isRead;
    @TableField("created_at")
    private LocalDateTime createdAt;
}
