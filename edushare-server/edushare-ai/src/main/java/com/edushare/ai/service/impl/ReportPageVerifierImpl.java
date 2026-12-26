package com.edushare.ai.service.impl;

import com.edushare.ai.provider.AiProvider;
import com.edushare.system.service.ReportPageVerifier;
import org.springframework.stereotype.Service;

import java.util.Collections;

/** 学信网报告页面 AI 识别实现：复用已有 AiProvider.chat，仅回答 YES/NO。 */
@Service
public class ReportPageVerifierImpl implements ReportPageVerifier {

    private final AiProvider aiProvider;

    public ReportPageVerifierImpl(AiProvider aiProvider) {
        this.aiProvider = aiProvider;
    }

    @Override
    public boolean isOnlineReport(String ocrText) {
        if (ocrText == null || ocrText.isBlank()) return false;
        String context = "你是学信网学籍在线验证报告页面判定助手。只回答 YES 或 NO。"
                + "判定标准：图片文字必须是教育部学籍在线验证报告或学信网学籍在线验证报告页面，"
                + "通常包含学籍在线验证报告、报告编号、在线验证码、姓名、学校名称等字段。"
                + "普通截图、营业执照、身份证、成绩单、毕业证一律回答 NO。只输出 YES 或 NO，不要解释。";
        String question = "请判定以下 OCR 文字是否为学信网学籍在线验证报告页面：\n" + ocrText;
        String answer = aiProvider.chat(context, Collections.emptyList(), question);
        return answer != null && answer.trim().toUpperCase().contains("YES");
    }

    @Override
    public boolean available() {
        String name = aiProvider.modelName();
        return name != null && !name.isBlank() && !"mock".equalsIgnoreCase(name);
    }
}
