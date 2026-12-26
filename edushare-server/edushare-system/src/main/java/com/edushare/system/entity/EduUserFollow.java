package com.edushare.system.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 用户关注关系表 edu_user_follow：user_id 关注 target_user_id */
@Data
@TableName("edu_user_follow")
public class EduUserFollow {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("user_id") private Long userId;
    @TableField("target_user_id") private Long targetUserId;
    @TableField("created_at") private LocalDateTime createdAt;
}
