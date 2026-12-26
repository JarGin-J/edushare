package com.edushare.notification.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内消息表 edu_notification。
 * type=COMMENT：插眼笔记有新评论时给插眼者生成提醒（commentId/commentContent 有值）；
 * type=PUBLISH：关注的用户发布的新笔记审核通过公开后给关注者生成提醒（actorId 为发布者）。
 */
@Data
@TableName("edu_notification")
public class EduNotification {
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 接收者 */
    @TableField("user_id")
    private Long userId;
    @TableField("note_id")
    private Long noteId;
    @TableField("comment_id")
    private Long commentId;
    /** 触发者：评论者 / 发布者 */
    @TableField("actor_id")
    private Long actorId;
    /** 评论内容摘要（PUBLISH 类型可为空） */
    @TableField("comment_content")
    private String commentContent;
    /** 通知类型：COMMENT / PUBLISH */
    @TableField("type")
    private String type;
    /** 是否已读：0 未读 / 1 已读 */
    @TableField("is_read")
    private Integer isRead;
    @TableField("created_at")
    private LocalDateTime createdAt;
}
