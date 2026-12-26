package com.edushare.system.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 学信网《学籍在线验证报告》页面 AI 判定（仅做页面类型识别，不推断学历真伪）。
 * 依赖倒置：system 定义契约，ai 模块实现；未配置 AI 时返回 false，拒绝进入自动认证流程。
 */
@Component
public class ReportPageAiChecker {
    private static final Logger log = LoggerFactory.getLogger(ReportPageAiChecker.class);
    private final ObjectProvider<ReportPageVerifier> verifierProvider;

    public ReportPageAiChecker(ObjectProvider<ReportPageVerifier> verifierProvider) {
        this.verifierProvider = verifierProvider;
    }

    /** true=图片是学信网学籍在线验证报告页面（含报告编号/教育部学籍在线验证报告等特征） */
    public boolean isOnlineReport(String ocrText) {
        if (ocrText == null || ocrText.isBlank()) return false;
        ReportPageVerifier verifier = verifierProvider.getIfAvailable();
        if (verifier == null || !verifier.available()) return false;
        try {
            return verifier.isOnlineReport(ocrText);
        } catch (Exception e) {
            log.warn("学信网报告 AI 判定失败，按非报告处理: {}", e.getMessage());
            return false;
        }
    }
}
