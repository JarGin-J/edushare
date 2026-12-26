package com.edushare.ai.dto;

import lombok.Data;
import java.util.List;
import java.util.Map;

/** FR-041~FR-047 课程群体匿名报告（展示样本量 + 最低人数检查） */
@Data
public class CourseInsight {
    private Long offeringId;
    /** FR-045 样本量说明：参与人数与笔记数量必须展示 */
    private Integer participantCount;
    private Integer noteCount;
    /** 教学反馈人数：对本课程笔记做过已掌握/未掌握标记的去重学生数 */
    private Integer feedbackCount = 0;
    private Map<String, Integer> knowledgeDistribution;
    private List<String> weakPoints;
    private List<String> suggestions;
    /** AI 评价三维度均分（0-100，保留 1 位小数；无有效分数时为 null） */
    private Double avgCompleteness;
    private Double avgAccuracy;
    private Double avgLogic;
    /** 有效分析篇数（最新有效评价数） */
    private Integer analyzedCount = 0;
    /** 近 8 周课程笔记上的行为数趋势（匿名聚合，按自然周） */
    private List<StatPoint> behaviorTrend;
    /** 人数低于阈值时为 true，不展示细分数据 */
    private boolean insufficientSample;
}
