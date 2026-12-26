package com.edushare.ai.provider;

import com.edushare.ai.dto.NoteAnalysisResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * AI 模拟实现：按设计文档 7.3 的结构返回一份可预测的分析结果。
 * 通过 edushare.ai.provider=mock 启用，无需真实 API key，便于本地开发与契约联调。
 * 真实接入时新增 DeepSeekAiProvider（@ConditionalOnProperty(provider=deepseek)）实现同一接口即可。
 */
@Component
@ConditionalOnProperty(name = "edushare.ai.provider", havingValue = "mock", matchIfMissing = true)
public class MockAiProvider implements AiProvider {

    @Value("${edushare.ai.model-name:mock-model}")
    private String modelName;

    @Value("${edushare.ai.model-version:v1}")
    private String modelVersion;

    @Override
    public NoteAnalysisResult analyze(String noteText, String courseName, String chapter) {
        NoteAnalysisResult result = new NoteAnalysisResult();
        result.setSummary("（模拟分析）本篇笔记来自课程「" + safe(courseName) + "」" +
                (chapter == null ? "" : "章节「" + chapter + "」") + "，内容已按结构化格式解析。");
        result.setCompleteness(80);
        result.setAccuracy(85);
        result.setLogic(78);

        NoteAnalysisResult.KnowledgePointResult kp = new NoteAnalysisResult.KnowledgePointResult();
        kp.setName("示例知识点");
        kp.setCoverage(75);
        kp.setConfidence(0.8);
        kp.setEvidence("（模拟）笔记中出现了相关概念描述");
        result.setKnowledgePoints(List.of(kp));

        NoteAnalysisResult.PossibleError err = new NoteAnalysisResult.PossibleError();
        err.setContent("（模拟）疑似错误原文");
        err.setReason("与常见定义不一致（模拟）");
        err.setSuggestion("建议核对教材相关章节");
        result.setPossibleErrors(List.of(err));

        result.setSuggestions(List.of("补充具体示例", "增加概念之间的对比说明"));
        result.setAnalyzedAt(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        result.setModelName(modelName());
        result.setModelVersion(modelVersion());
        return result;
    }

    @Override
    public String chat(String contextText, List<String[]> history, String question) {
        return "（模拟回答）你问的是「" + safe(question) + "」。"
                + (contextText == null || contextText.isBlank()
                    ? "当前没有绑定学习上下文，以下是通用说明。"
                    : "根据你提供的学习上下文，相关内容主要围绕其中的核心概念展开。")
                + " 这是模拟数据，配置真实 AI Provider 后可获得基于笔记内容的实际回答。";
    }

    @Override
    public String modelName() {
        return modelName;
    }

    @Override
    public String modelVersion() {
        return modelVersion;
    }

    private static String safe(String s) {
        return s == null ? "未指定课程" : s;
    }
}
