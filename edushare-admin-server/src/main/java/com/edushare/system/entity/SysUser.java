package com.edushare.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 用户表 sys_user */
@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String password;
    private String nickname;
    private String avatar;
    private Long schoolId;
    private String bio;
    /** 角色：STUDENT 学生 / ADMIN 管理员（审核接口需要 ADMIN） */
    private String role;
    /** 学校认证状态：UNVERIFIED 未认证 / PENDING 待审核 / CERTIFIED 已认证 / REJECTED 已驳回 */
    private String certStatus;
    /** 学籍报告识别的真实姓名 */
    private String certRealName;
    /** 学籍报告识别并确认的学校 ID */
    private Long certSchoolId;
    /** 认证审核管理员 ID */
    private Long certAuditedBy;
    /** 认证审核时间 */
    private LocalDateTime certAuditedAt;
    /** 认证驳回原因 */
    private String certReason;
    /** 学信网在线验证报告截图 URL */
    @TableField("cert_report_image_url")
    private String certReportImageUrl;
    private Integer status;
    private Integer deleted;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
