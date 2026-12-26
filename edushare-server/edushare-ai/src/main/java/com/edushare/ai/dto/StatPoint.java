package com.edushare.ai.dto;

import lombok.Data;

/**
 * 通用统计点（label-value），用于近 N 周趋势折线图。
 */
@Data
public class StatPoint {
    private String label;   // 如 "07-14" 周标签
    private Integer value;  // 计数

    public StatPoint() {}

    public StatPoint(String label, Integer value) {
        this.label = label;
        this.value = value;
    }
}
