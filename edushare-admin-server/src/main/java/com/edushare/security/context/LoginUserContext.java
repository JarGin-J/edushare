package com.edushare.security.context;

/** 当前登录用户上下文，由 JWT 过滤器写入，业务层通过它取当前用户。 */
public final class LoginUserContext {

    private LoginUserContext() {
    }

    private static final ThreadLocal<Long> CURRENT_USER = new ThreadLocal<>();

    public static void setUserId(Long userId) {
        CURRENT_USER.set(userId);
    }

    public static Long getUserId() {
        return CURRENT_USER.get();
    }

    public static void clear() {
        CURRENT_USER.remove();
    }
}
