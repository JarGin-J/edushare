package com.edushare.ai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** AI 分析异步任务表 ai_analysis_task */
@Data
@TableName("ai_analysis_task")
public class AiAnalysisTask {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("task_key") private String taskKey;
    @TableField("note_id") private Long noteId;
    @TableField("note_version") private Integer noteVersion;
    /** WAITING / PROCESSING / SUCCESS / FAILED */
    private String status;
    @TableField("retry_count") private Integer retryCount;
    @TableField("error_msg") private String errorMsg;
    @TableField("created_at") private LocalDateTime createdAt;
    @TableField("last_run_at") private LocalDateTime lastRunAt;
}
