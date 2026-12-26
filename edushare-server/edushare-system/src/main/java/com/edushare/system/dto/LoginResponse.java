package com.edushare.system.dto;

import lombok.Data;

/** 登录响应：签发 JWT，客户端保存后携带 Authorization。 */
@Data
public class LoginResponse {

    private String token;
    /** 刷新令牌：长期有效，仅用于换发 access token */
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
