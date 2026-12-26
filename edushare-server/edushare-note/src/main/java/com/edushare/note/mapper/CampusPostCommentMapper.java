package com.edushare.note.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.note.entity.CampusPostComment;
import org.apache.ibatis.annotations.Mapper;

/** 校园圈帖子评论数据访问层 */
@Mapper
public interface CampusPostCommentMapper extends BaseMapper<CampusPostComment> {
}
