package com.edushare.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.ai.entity.AiNoteEvaluation;
import org.apache.ibatis.annotations.Mapper;

/** AI 笔记分析结果数据访问层 */
@Mapper
public interface AiNoteEvaluationMapper extends BaseMapper<AiNoteEvaluation> {
}
