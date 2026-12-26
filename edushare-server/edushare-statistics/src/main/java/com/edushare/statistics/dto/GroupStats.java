package com.edushare.statistics.dto;

import lombok.Data;
import java.util.Map;

/** 课程群体匿名聚合统计（FR-041） */
@Data
public class GroupStats {
    private Integer participantCount;
    private Integer noteCount;
    private Map<String, Integer> knowledgeDistribution;
    private Map<String, Integer> weakPoints;
}
