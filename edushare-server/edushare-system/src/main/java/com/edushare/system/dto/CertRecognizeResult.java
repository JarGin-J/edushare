package com.edushare.system.dto;

import lombok.Data;

import java.util.List;

/**
 * 学籍报告 OCR 识别结果（仅预览，不直接写入认证状态）。
 * 用户核对后调用 submit 提交认证。
 */
@Data
public class CertRecognizeResult {
    /** OCR 识别出的真实姓名 */
    private String realName;
    /** OCR 识别出的学校名称原文 */
    private String schoolNameRaw;
    /** 自动匹配到的学校 ID（唯一命中时非空） */
    private Long matchedSchoolId;
    /** 自动匹配到的学校名称 */
    private String matchedSchoolName;
    /** 匹配状态：UNIQUE 唯一命中 / CANDIDATES 多个候选 / NONE 未匹配 */
    private String matchStatus;
    /** 候选学校（matchStatus=CANDIDATES 时需用户选择） */
    private List<com.edushare.system.dto.SchoolCandidate> candidates;
    /** 原始 OCR 全文（供用户核对） */
    private String ocrText;
    /** AI 核验学校真实性：REAL 真实 / FAKE 不存在 / UNKNOWN 无法判断（需人工复核） */
    private String aiVerification;
    /** AI 核验后自动新建的学校 ID（库里没有的新学校，AI 判定真实后直接入库） */
    private Long newSchoolId;
    /** AI 核验后自动新建的学校名称 */
    private String newSchoolName;
    /** 是否需要人工复核（AI 无法判断的新学校） */
    private Boolean needManualReview;
    /** AI 判定上传图片是否为学信网学籍在线验证报告页面：YES / NO */
    private String reportPageCheck;
    /** 学信网截图访问 URL（上传成功后返回，供用户与审核员核对） */
    private String reportImageUrl;
}
