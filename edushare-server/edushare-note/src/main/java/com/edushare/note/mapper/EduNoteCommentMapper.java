package com.edushare.note.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.note.entity.EduNoteComment;
import org.apache.ibatis.annotations.Mapper;

/** EduNoteComment 数据访问层 */
@Mapper
public interface EduNoteCommentMapper extends BaseMapper<EduNoteComment> {
}
