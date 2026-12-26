package com.edushare.note.dto;

import lombok.Data;

/** 笔记搜索条件（FR-026 按标题/课程/章节/知识点/关键词） */
@Data
public class NoteQueryRequest {
    private String title;
    private Long offeringId;
    private Long chapterId;
    private Long knowledgePointId;
    private String keyword;
    /** 排序口径：LATEST（默认，按创建时间）/ RECOMMEND（基于真实学习行为的兴趣加权）/ RANDOM（随机展示） */
    private String sortBy;
    /** true 时仅返回当前用户自己的笔记（含私有），过滤掉他人笔记 */
    private Boolean mineOnly;
    /** true 时仅返回所属开课实例学校与当前用户认证学校一致的笔记 */
    private Boolean onlySchool;
    /** true 时仅返回当前用户点赞过的笔记 */
    private Boolean likedOnly;
    private Integer page = 1;
    private Integer size = 20;
}
