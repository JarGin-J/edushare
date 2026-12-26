package com.edushare.learningpass.dto;

import lombok.Data;
import java.util.List;

/** 课程同步结果，区分新增/已有/更新/无法匹配/已归档（FR-012） */
@Data
public class ImportResultDTO {
    private List<CourseMatchDTO> added;
    private List<CourseMatchDTO> existing;
    private List<CourseMatchDTO> updated;
    private List<CourseMatchDTO> unmatched;
    private List<CourseMatchDTO> archived;
    private Long taskId;
}
