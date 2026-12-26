package com.edushare.system.service;

import com.edushare.system.dto.*;

import java.util.List;

/**
 * 学校认证业务契约：
 * 1) OCR 识别学信网学籍在线报告，提取姓名与学校并匹配 edu_school（仅预览，不落库）；
 * 2) 用户核对后提交认证（状态 PENDING）；
 * 3) 管理员审核通过（CERTIFIED）或驳回（REJECTED）；
 * 4) 查询认证状态；列出待审核用户（管理员）。
 */
public interface CertificationService {

    /** OCR 识别 + 字段提取 + 学校匹配（不写认证状态） */
    CertRecognizeResult recognize(Long userId, CertRecognizeRequest request);

    /** 用户提交认证（需处于可提交状态），落库 PENDING */
    void submit(Long userId, CertSubmitRequest request);

    /** 查询当前用户认证状态 */
    CertStatusResponse status(Long userId);

    /** 全部学校列表（OCR 匹配不到时供用户手动选择） */
    List<SchoolCandidate> schools();
}
