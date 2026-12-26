package com.edushare.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 新学校核验申请 edu_school_verify_request。
 * AI 无法判断真实性的新学校，先落此表发管理端人工审核；审核通过才创建 edu_school 并对用户放行。
 */
@Data
@TableName("edu_school_verify_request")
public class EduSchoolVerifyRequest {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("school_name")
    private String schoolName;
    /** 发起用户（需要该校认证的用户） */
    @TableField("user_id")
    private Long userId;
    /** PENDING 待审核 / APPROVED 通过 / REJECTED 驳回 */
    private String status;
    /** 驳回原因 */
    private String reason;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("audited_at")
    private LocalDateTime auditedAt;
    /** 审核通过后创建的学校 ID */
    @TableField("school_id")
    private Long schoolId;
    /** 申请人真实姓名 */
    @TableField("real_name")
    private String realName;
    /** 学信网在线验证报告截图 URL */
    @TableField("report_image_url")
    private String reportImageUrl;
    /** 识别出的学校名称原文（供人工审核核对） */
    @TableField("school_name_raw")
    private String schoolNameRaw;
}
