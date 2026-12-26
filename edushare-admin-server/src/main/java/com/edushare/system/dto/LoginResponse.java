package com.edushare.system.dto;

import lombok.Data;

/** B 端管理员登录响应：签发 JWT，前端保存后携带 Authorization。 */
@Data
public class LoginResponse {
    private String token;
    private String refreshToken;
    private Long userId;
    private String username;
    private String nickname;
    private String avatar;

    public LoginResponse(String token, String refreshToken, Long userId, String username, String nickname, String avatar) {
        this.token = token;
        this.refreshToken = refreshToken;
        this.userId = userId;
        this.username = username;
        this.nickname = nickname;
        this.avatar = avatar;
    }
}
