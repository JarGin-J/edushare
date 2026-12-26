package com.edushare.ai.service;

import java.util.Map;

/**
 * AI 生成内容用户维度记录服务。
 * 记录失败必须静默降级，绝不影响主 AI 流程。
 */
public interface AiContentRecordService {

    /** 记录一次 AI 生成内容（失败静默） */
    void record(Long userId, String scene, String title, String contentSummary, String modelName);

    /** 归纳查询：按 scene 分组计数 + 最近记录缩略 + 总数；失败降级返回空 Map */
    Map<String, Object> summary(Long userId);
}
