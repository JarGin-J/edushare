package com.edushare.note.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.util.List;

/** POST /api/v1/notes 创建笔记 */
@Data
public class NoteCreateRequest {
    /** 开课实例 ID：COURSE 时必填，OTHER 时可空 */
    private Long offeringId;
    /** 归属类型：COURSE 课程笔记 / OTHER 其它，默认 COURSE */
    private String scopeType = "COURSE";
    /** 课程主体 ID（可选；COURSE 时可由后端从开课实例补全） */
    private Long courseId;
    @NotBlank private String title;
    private String content;
    /** 话题/标签列表 */
    private List<String> topics;
    /** 是否公开到课程空间，默认私有（FR-022） */
    private Boolean share = false;
}
