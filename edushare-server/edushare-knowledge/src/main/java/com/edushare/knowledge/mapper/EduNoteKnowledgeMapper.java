package com.edushare.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.knowledge.entity.EduNoteKnowledge;
import org.apache.ibatis.annotations.Mapper;

/** 笔记-知识点关联数据访问层 */
@Mapper
public interface EduNoteKnowledgeMapper extends BaseMapper<EduNoteKnowledge> {
}
