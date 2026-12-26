package com.edushare.system.dto;

import lombok.Data;

/** GET /api/v1/users/{id}/profile 用户公开资料（仅公开字段，绝不含密码） */
@Data
public class UserProfileResponse {
    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private String bio;
    /** 学校认证状态：UNVERIFIED / PENDING / CERTIFIED / REJECTED */
    private String certStatus;
}
