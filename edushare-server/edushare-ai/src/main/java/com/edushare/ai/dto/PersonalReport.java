package com.edushare.ai.dto;

import lombok.Data;
import java.util.List;
import java.util.Map;

/** FR-037~FR-040 个人学习报告（聚合结构化数据，附免责声明） */
@Data
public class PersonalReport {
    private Integer totalNotes;
    /** 真实学习行为：笔记浏览次数（基于 edu_user_behavior，客观计数不推断掌握程度） */
    private Integer viewCount = 0;
    /** 掌握三态统计（基于笔记收藏的 mastered_status；未收藏的笔记计入未学习） */
    private Integer masteredCount = 0;
    private Integer unmasteredCount = 0;
    private Integer unstudiedCount = 0;
    private Map<String, Integer> knowledgeCoverage;
    private List<String> weakPoints;
    private List<String> trend;
    private List<String> suggestions;
    /** AI 评价三维度均分（0-100，保留 1 位小数；无有效分数时为 null） */
    private Double avgCompleteness;
    private Double avgAccuracy;
    private Double avgLogic;
    /** 有效分析篇数（最新有效评价数） */
    private Integer analyzedCount = 0;
    /** 近 8 周学习行为数趋势（按自然周聚合） */
    private List<StatPoint> behaviorTrend;
    /** 近 8 周笔记产出数趋势（按自然周聚合） */
    private List<StatPoint> noteTrend;
    /** 必须说明：分析基于笔记内容，不等同考试成绩或真实掌握程度 */
    private String disclaimer = "本报告基于笔记内容生成，属于辅助分析，不代表真实考试成绩或确定的知识掌握程度。";
}
