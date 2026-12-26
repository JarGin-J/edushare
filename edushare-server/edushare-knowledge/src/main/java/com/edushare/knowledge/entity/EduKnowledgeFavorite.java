package com.edushare.knowledge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 收藏夹（合集）：私有 / 公共共享 / 指定用户共享 */
@Data
@TableName("edu_knowledge_favorite")
public class EduKnowledgeFavorite {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("user_id") private Long userId;
    private String name;
    private String description;
    /** 可见性：PRIVATE 私有 / PUBLIC 公共共享 / SHARED 指定用户共享 */
    private String visibility;
    /** 是否默认收藏夹：1 是（不可删除/改名） 0 否 */
    @TableField("is_default") private Integer isDefault;
    @TableField("sort_order") private Integer sortOrder;
    @TableField("created_at") private LocalDateTime createdAt;
    @TableField("updated_at") private LocalDateTime updatedAt;
    /** 非表字段：当前访问者权限 OWNER / EDIT / VIEW，前端据此显示编辑按钮 */
    @TableField(exist = false) private String myPermission;
}
