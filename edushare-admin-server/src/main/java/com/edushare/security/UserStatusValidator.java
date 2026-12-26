package com.edushare.security;

/** 账号状态校验器：JWT 验签后确认账号未被封禁/删除。由 system 模块实现。 */
public interface UserStatusValidator {
    boolean isUserActive(Long userId);
}
