package com.edushare.ai.service;

/** 后台执行 AI 分析的异步任务接口（MVP：Spring @Async + 任务表） */
public interface AiAnalysisTaskExecutor {
    /** 执行单个任务；成功写结果、失败写错误信息并支持重试 */
    void execute(Long taskId);
    /** 失败任务重试 */
    void retryFailed(Long taskId);
}
