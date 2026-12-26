package com.edushare.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.security.UserStatusValidator;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysUserMapper;
import org.springframework.stereotype.Component;

/** 基于 sys_user 的账号状态校验：封禁（status!=1）或删除后立即让旧 JWT 失效。 */
@Component
public class UserStatusValidatorImpl implements UserStatusValidator {

    private final SysUserMapper userMapper;

    public UserStatusValidatorImpl(SysUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public boolean isUserActive(Long userId) {
        if (userId == null) return false;
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getId, userId)
                .eq(SysUser::getDeleted, 0)
                .last("LIMIT 1"));
        return user != null && user.getStatus() != null && user.getStatus() == 1;
    }
}
