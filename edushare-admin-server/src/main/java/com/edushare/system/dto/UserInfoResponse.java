package com.edushare.system.dto;

import lombok.Data;

/** GET /api/v1/users/me 当前登录管理员信息（不含密码） */
@Data
public class UserInfoResponse {
    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private Long schoolId;
    private String bio;
    /** 角色：STUDENT / ADMIN */
    private String role;
    /** 学校认证状态：UNVERIFIED / PENDING / CERTIFIED / REJECTED */
    private String certStatus;
    private String certSchoolName;
}
