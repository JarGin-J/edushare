package com.edushare.statistics.service;

import com.edushare.statistics.dto.PersonalStats;
import com.edushare.statistics.dto.GroupStats;

/** 统计聚合业务契约（对应 FR-037~FR-047 的数据聚合部分） */
public interface StatisticsService {
    /** 个人知识点覆盖统计（FR-037） */
    PersonalStats personalStats(Long userId);
    /** 课程群体匿名聚合（FR-041），userId 用于课程成员鉴权 */
    GroupStats groupStats(Long userId, Long offeringId);
}
