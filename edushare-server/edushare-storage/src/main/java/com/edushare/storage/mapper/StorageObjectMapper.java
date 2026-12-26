package com.edushare.storage.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.storage.entity.StorageObject;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface StorageObjectMapper extends BaseMapper<StorageObject> {
}
