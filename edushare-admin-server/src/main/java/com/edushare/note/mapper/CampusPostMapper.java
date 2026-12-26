package com.edushare.note.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.note.entity.CampusPost;
import org.apache.ibatis.annotations.Mapper;

/** 校园圈帖子数据访问层 */
@Mapper
public interface CampusPostMapper extends BaseMapper<CampusPost> {
}
