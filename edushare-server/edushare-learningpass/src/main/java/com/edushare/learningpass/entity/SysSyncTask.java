package com.edushare.learningpass.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 课程同步任务表 sys_sync_task */
@Data
@TableName("sys_sync_task")
public class SysSyncTask {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("user_id") private Long userId;
    private String source;
    private String status;
    @TableField("total_count") private Integer totalCount;
    @TableField("success_count") private Integer successCount;
    @TableField("fail_count") private Integer failCount;
    @TableField("result_json") private String resultJson;
    @TableField("error_msg") private String errorMsg;
    @TableField("created_at") private LocalDateTime createdAt;
}
