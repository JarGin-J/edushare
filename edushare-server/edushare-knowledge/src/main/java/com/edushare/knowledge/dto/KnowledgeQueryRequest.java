package com.edushare.knowledge.dto;

import lombok.Data;

/** GET /api/v1/knowledge/search 知识检索条件（FR-052 分类检索） */
@Data
public class KnowledgeQueryRequest {
    private String keyword;
    private Long schoolId;
    private Long courseId;
    private Long chapterId;
    private Long knowledgePointId;
    private String fileType;
    private Integer page = 1;
    private Integer size = 20;
}
