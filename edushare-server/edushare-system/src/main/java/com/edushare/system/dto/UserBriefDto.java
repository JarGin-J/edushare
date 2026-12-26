package com.edushare.system.dto;

import lombok.Data;

/** 用户搜索/关注列表中的用户简要信息（不含密码等敏感字段） */
@Data
public class UserBriefDto {
    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private String bio;
    /** 学校认证状态：UNVERIFIED / PENDING / CERTIFIED / REJECTED */
    private String certStatus;
    /** 用户认证学校 id（取 SysUser.certSchoolId） */
    private Long schoolId;
}
