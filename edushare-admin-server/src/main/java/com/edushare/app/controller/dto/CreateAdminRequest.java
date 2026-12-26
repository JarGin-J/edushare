package com.edushare.app.controller.dto;

/** POST /admin/admins 请求体：新建管理员账号。 */
public class CreateAdminRequest {
    private String username;
    private String nickname;
    private String password;

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
