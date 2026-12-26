package com.edushare.system.dto;

import lombok.Data;

/** 提交学校认证请求：用户核对 OCR 结果后提交 */
@Data
public class CertSubmitRequest {
    /** 用户确认的真实姓名 */
    private String realName;
    /** 用户确认/选择的学校 ID */
    private Long schoolId;
    /** 学信网在线验证报告截图 base64（可带 data:image/...;base64, 前缀） */
    private String imageBase64;
    /** AI 已确认该学校为新设真实学校（自动认证通过） */
    private Boolean aiConfirmedNewSchool;
}
