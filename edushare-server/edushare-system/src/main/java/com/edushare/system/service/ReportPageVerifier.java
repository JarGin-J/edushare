package com.edushare.system.service;

/** 学信网学籍在线验证报告页面识别契约（由 ai 模块用现有 AiProvider 实现，避免循环依赖）。 */
public interface ReportPageVerifier {
    /** 判定 OCR 文本是否为学信网《学籍在线验证报告》页面 */
    boolean isOnlineReport(String ocrText);
    /** AI 是否可用 */
    default boolean available() { return true; }
}
