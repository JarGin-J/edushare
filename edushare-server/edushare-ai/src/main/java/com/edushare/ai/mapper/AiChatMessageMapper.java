package com.edushare.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.ai.entity.AiChatMessage;
import org.apache.ibatis.annotations.Mapper;

/** AiChatMessage 数据访问层 */
@Mapper
public interface AiChatMessageMapper extends BaseMapper<AiChatMessage> {
}
