package com.edushare.file.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.file.entity.SysFile;
import org.apache.ibatis.annotations.Mapper;

/** SysFile 数据访问层 */
@Mapper
public interface SysFileMapper extends BaseMapper<SysFile> {
}
