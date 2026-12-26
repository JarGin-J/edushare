package com.edushare.note.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 校园圈帖子点赞表 campus_post_like */
@Data
@TableName("campus_post_like")
public class CampusPostLike {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("post_id") private Long postId;
    @TableField("user_id") private Long userId;
    @TableField("created_at") private LocalDateTime createdAt;
}
