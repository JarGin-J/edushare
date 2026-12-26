package com.edushare.knowledge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 收藏夹共享授权：指定用户共享（SHARED）时记录被授权用户与权限 */
@Data
@TableName("edu_favorite_grant")
public class EduFavoriteGrant {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("favorite_id") private Long favoriteId;
    @TableField("user_id") private Long userId;
    /** 权限：VIEW 仅查看 / EDIT 可编辑 */
    private String permission;
    @TableField("created_at") private LocalDateTime createdAt;
}
