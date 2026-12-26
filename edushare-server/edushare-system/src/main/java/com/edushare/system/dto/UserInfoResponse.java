package com.edushare.system.dto;

import lombok.Data;

/** GET /api/v1/users/me 当前用户信息（不含密码） */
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
    /** 学校认证状态：UNVERIFIED / PENDING / CERTIFIED / REJECTED（我的页面小标用） */
    private String certStatus;
    /** 已认证学校名称（CERTIFIED 时展示） */
    private String certSchoolName;
}
