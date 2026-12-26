package com.edushare.system.service;

/**
 * 学校真实性 AI 核验（依赖倒置：system 定义契约，ai 模块用现有 AiProvider 实现，避免循环依赖）。
 */
public interface SchoolVerificationService {

    /** 核验学校是否真实存在：REAL 真实存在 / FAKE 不存在 / UNKNOWN 无法判断（需人工复核） */
    String verify(String schoolName);

    /** 判断 AI 核验是否可用（未配置 AI 时返回 false，走人工审核） */
    default boolean available() { return true; }
}
