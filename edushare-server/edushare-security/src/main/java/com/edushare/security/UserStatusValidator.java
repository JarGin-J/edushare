package com.edushare.security;

/**
 * 用户账号状态校验器：JWT 验签后进一步确认账号是否仍可用（未被封禁/删除）。
 * 由业务模块（system）实现，避免 security 模块反向依赖 system 造成循环依赖。
 */
public interface UserStatusValidator {
    /** 账号是否存在、未删除且状态为启用（status=1）。 */
    boolean isUserActive(Long userId);
}
