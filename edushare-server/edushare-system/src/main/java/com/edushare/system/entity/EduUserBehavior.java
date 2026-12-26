package com.edushare.system.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 用户学习行为记录表 edu_user_behavior（推荐与个人分析数据源） */
@Data
@TableName("edu_user_behavior")
public class EduUserBehavior {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("user_id") private Long userId;
    /** 行为：VIEW 浏览 / COLLECT 收藏 / MASTERY 掌握标记 / AI_ANALYZE AI分析 */
    @TableField("behavior_type") private String behaviorType;
    /** 对象类型：NOTE/KNOWLEDGE/COURSE */
    @TableField("target_type") private String targetType;
    @TableField("target_id") private Long targetId;
    @TableField("created_at") private LocalDateTime createdAt;
}
