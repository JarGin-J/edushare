package com.edushare.note.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.note.entity.EduNote;
import org.apache.ibatis.annotations.Mapper;

/** EduNote 数据访问层 */
@Mapper
public interface EduNoteMapper extends BaseMapper<EduNote> {
}
