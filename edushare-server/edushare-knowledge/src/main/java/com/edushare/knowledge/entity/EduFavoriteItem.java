package com.edushare.knowledge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 收藏夹条目：知识内容(KNOWLEDGE) 或 外部文件(FILE)，含收藏夹内置顶 */
@Data
@TableName("edu_favorite_item")
public class EduFavoriteItem {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("favorite_id") private Long favoriteId;
    /** KNOWLEDGE / FILE */
    @TableField("item_type") private String itemType;
    /** 知识内容 ID 或 文件 ID */
    @TableField("item_id") private Long itemId;
    private String title;
    private Integer pinned;
    @TableField("sort_order") private Integer sortOrder;
    @TableField("created_at") private LocalDateTime createdAt;
}
