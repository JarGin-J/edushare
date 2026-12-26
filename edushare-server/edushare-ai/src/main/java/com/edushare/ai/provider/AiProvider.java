package com.edushare.ai.provider;

import com.edushare.ai.dto.NoteAnalysisResult;
import java.util.List;

/**
 * AI 服务提供者抽象。真实 DeepSeek 实现与模拟实现均实现此接口，
 * 由配置 edushare.ai.provider 决定注入哪一个，密钥只在服务端。
 */
public interface AiProvider {
    /** 对笔记文本执行分析，返回结构化结果 */
    NoteAnalysisResult analyze(String noteText, String courseName, String chapter);
    /** 学习问答：基于上下文文本回答用户问题，返回自然语言回答 */
    String chat(String contextText, List<String[]> history, String question);
    /** 模型名称（用于报告留痕） */
    String modelName();
    /** 模型版本 */
    String modelVersion();
}
