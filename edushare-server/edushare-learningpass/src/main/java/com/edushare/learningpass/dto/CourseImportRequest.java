package com.edushare.learningpass.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import java.util.List;

/** POST /api/v1/learningpass/import 导入课程数据 */
@Data
public class CourseImportRequest {
    /** 数据来源：LEARNING_PASS */
    private String source = "LEARNING_PASS";
    @NotEmpty(message = "课程列表不能为空")
    private List<ImportedCourseDTO> courses;
}
