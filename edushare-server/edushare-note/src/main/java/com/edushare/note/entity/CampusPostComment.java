package com.edushare.note.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 校园圈帖子评论表 campus_post_comment（支持楼中楼 parent_id） */
@Data
@TableName("campus_post_comment")
public class CampusPostComment {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("post_id") private Long postId;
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
