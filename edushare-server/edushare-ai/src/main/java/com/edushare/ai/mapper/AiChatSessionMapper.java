package com.edushare.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.ai.entity.AiChatSession;
import org.apache.ibatis.annotations.Mapper;

/** AiChatSession 数据访问层 */
@Mapper
public interface AiChatSessionMapper extends BaseMapper<AiChatSession> {
}
