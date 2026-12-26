package com.edushare.system.service;

import com.edushare.system.dto.LoginRequest;
import com.edushare.system.dto.LoginResponse;
import com.edushare.system.dto.UserInfoResponse;

/** B 端管理员认证服务（登录、刷新令牌、当前用户信息） */
public interface AuthService {
    LoginResponse login(LoginRequest request);
    LoginResponse refresh(String refreshToken);
    UserInfoResponse getProfile(Long userId);
}
