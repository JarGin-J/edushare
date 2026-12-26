package com.edushare.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.ai.entity.AiAnalysisTask;
import org.apache.ibatis.annotations.Mapper;

/** AI 分析任务数据访问层 */
@Mapper
public interface AiAnalysisTaskMapper extends BaseMapper<AiAnalysisTask> {
}
