package com.edushare.statistics.dto;

import lombok.Data;
import java.util.List;
import java.util.Map;

/** 个人知识点覆盖统计（FR-037） */
@Data
public class PersonalStats {
    private Integer totalNotes;
    /** 真实计数字段：笔记数（与 totalNotes 同口径） */
    private Integer noteCount;
    /** 真实计数字段：用户收藏的笔记数 */
    private Integer favoriteCount;
    /** 真实计数字段：已加入课程数（按 offeringId 去重） */
    private Integer courseCount;
    /** 真实计数字段：校园圈发帖数（campus_post 按 user_id 计数） */
    private Integer campusPostCount;
    /** 真实计数字段：我点赞过的笔记数（edu_note_like 按 user_id 计数） */
    private Integer likeCount = 0;
    private Map<String, Integer> knowledgeCoverage;
    private List<String> weakPoints;
    /** 学习趋势（FR-039） */
    private List<String> trend;
    /** 复习建议（FR-040） */
    private List<String> suggestions;
    /** 免责声明：分析基于笔记内容，不等同考试成绩或真实掌握程度 */
    private String disclaimer = "本报告基于笔记内容生成，属于辅助分析，不代表真实考试成绩或确定的知识掌握程度。";
}
