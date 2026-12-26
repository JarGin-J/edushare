package com.edushare.app.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.app.entity.AiApiKey;
import org.apache.ibatis.annotations.Mapper;

/** B 端 AI 密钥配置 Mapper。 */
@Mapper
public interface AiApiKeyMapper extends BaseMapper<AiApiKey> {
}
