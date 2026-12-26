package com.edushare.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.edushare.notification.entity.EduNotification;
import org.apache.ibatis.annotations.Mapper;

/** 站内消息数据访问层 */
@Mapper
public interface EduNotificationMapper extends BaseMapper<EduNotification> {
}
