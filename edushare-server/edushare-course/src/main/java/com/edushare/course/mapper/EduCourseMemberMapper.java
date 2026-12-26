package com.edushare.course.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.course.entity.EduCourseMember;
import org.apache.ibatis.annotations.Mapper;

/** EduCourseMember 数据访问层 */
@Mapper
public interface EduCourseMemberMapper extends BaseMapper<EduCourseMember> {
}
