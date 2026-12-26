package com.edushare.ai.dto;

import lombok.Data;

@Data
public class CourseNoteSummaryResponse {
    private String summary;    // AI生成的课程笔记总结
    private Integer noteCount; // 参与总结的笔记篇数
    private String modelName;
    private Boolean cached;
}
