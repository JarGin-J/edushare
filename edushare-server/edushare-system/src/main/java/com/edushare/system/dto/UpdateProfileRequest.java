package com.edushare.system.dto;

import lombok.Data;

/** PUT /api/v1/users/me 修改个人资料（昵称/头像/简介） */
@Data
public class UpdateProfileRequest {
    private String nickname;
    private String avatar;
    private String bio;
}
