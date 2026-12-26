package com.edushare.system.service;

import com.edushare.system.dto.ChangePasswordRequest;
import com.edushare.system.dto.LoginRequest;
import com.edushare.system.dto.LoginResponse;
import com.edushare.system.dto.RegisterRequest;
import com.edushare.system.dto.UpdateProfileRequest;
import com.edushare.system.dto.UserInfoResponse;

/** 用户认证与个人资料业务契约（FR-001~FR-005） */
public interface AuthService {
    /** FR-001 注册 */
    void register(RegisterRequest request);
    /** FR-002 登录并签发 JWT（含 refresh token） */
    LoginResponse login(LoginRequest request);
    /** 用 refresh token 换发新的 access token */
    LoginResponse refresh(String refreshToken);
    /** FR-003 退出（仅作废当前设备会话，不影响同一账号其他设备） */
    void logout(Long userId, String sessionId);
    /** FR-004 修改昵称/头像/简介 */
    void updateProfile(Long userId, UpdateProfileRequest request);
    /** 修改密码：校验原密码后更新为 bcrypt 新密码 */
    void changePassword(Long userId, ChangePasswordRequest request);
    /** 当前用户信息 */
    UserInfoResponse getProfile(Long userId);
    /** 上传用户头像（对象存储 bizType=avatar），返回访问 URL 并写入用户资料 */
    String uploadAvatar(Long userId, org.springframework.web.multipart.MultipartFile file);
}
