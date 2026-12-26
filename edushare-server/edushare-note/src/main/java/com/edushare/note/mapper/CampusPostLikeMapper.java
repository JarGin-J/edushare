package com.edushare.note.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.note.entity.CampusPostLike;
import org.apache.ibatis.annotations.Mapper;

/** 校园圈帖子点赞数据访问层 */
@Mapper
public interface CampusPostLikeMapper extends BaseMapper<CampusPostLike> {
}
