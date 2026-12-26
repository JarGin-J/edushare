package com.edushare.ai.service.impl;

import com.edushare.ai.provider.AiProvider;
import com.edushare.system.service.SchoolVerificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Collections;

/**
 * 学校真实性 AI 核验实现（ai 模块依赖 system，实现 system 定义的接口，避免循环依赖）。
 * 复用现有 AiProvider.chat 走文本核验：让模型只回答 REAL / FAKE / UNKNOWN。
 * 任何异常或未配置都回落 UNKNOWN，交管理端人工审核，绝不因 AI 故障阻断认证。
 */
@Service
public class SchoolVerificationServiceImpl implements SchoolVerificationService {

    private static final Logger log = LoggerFactory.getLogger(SchoolVerificationServiceImpl.class);

    private final AiProvider aiProvider;

    public SchoolVerificationServiceImpl(AiProvider aiProvider) {
        this.aiProvider = aiProvider;
    }

    @Override
    public String verify(String schoolName) {
        if (schoolName == null || schoolName.isBlank()) return "UNKNOWN";
        try {
            String context = "你是学校名称真实性核验助手。判断用户给出的名称是否为真实存在的高等学校（大学/学院）。"
                    + "只回答三个词之一：REAL（真实存在）、FAKE（明显不存在或虚构）、UNKNOWN（无法判断）。"
                    + "不要输出任何其他内容。";
            String answer = aiProvider.chat(context, Collections.emptyList(),
                    "请核验学校名称：" + schoolName);
            if (answer == null || answer.isBlank()) return "UNKNOWN";
            String v = answer.trim().toUpperCase();
            if (v.contains("REAL") && !v.contains("FAKE") && !v.contains("UNKNOWN")) return "REAL";
            if (v.contains("FAKE")) return "FAKE";
            return "UNKNOWN";
        } catch (Exception e) {
            log.warn("AI 核验学校真实性失败，回落人工审核：{}", e.getMessage());
            return "UNKNOWN";
        }
    }

    @Override
    public boolean available() {
        try {
            // Mock Provider 不参与真实核验；仅真实模型名称非空时认为可用
            String name = aiProvider.modelName();
            return name != null && !name.isBlank() && !"mock".equalsIgnoreCase(name);
        } catch (Exception e) {
            return false;
        }
    }
}
