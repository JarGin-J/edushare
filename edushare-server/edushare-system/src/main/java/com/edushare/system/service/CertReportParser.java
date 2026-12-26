package com.edushare.system.service;

import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 学信网学籍在线报告的 OCR 文本字段提取。
 * OCR（Tesseract）输出的中文常被空格拆开（如「姓 名」「四川大学锦江学院」→「四 川 大 学」），
 * 因此先做归一化：去掉中文字符之间的空格，再按标签匹配姓名与学校。
 *
 * 支持的标签（学信网报告固定字段）：
 *   姓名 / 学校名称 / 证件号码 等
 */
@Component
public class CertReportParser {

    /** 提取到的字段 */
    public static class Fields {
        public String realName;
        public String schoolName;
    }

    /**
     * 从 OCR 文本提取真实姓名与学校名称。
     * 先按行归一化，再逐行用「标签[:：]? 值」模式匹配。
     */
    public Fields parse(String ocrText) {
        Fields f = new Fields();
        if (ocrText == null || ocrText.isBlank()) return f;

        String[] lines = ocrText.split("\\r?\\n");
        for (String raw : lines) {
            String line = normalize(raw);
            if (line.isEmpty()) continue;

            // 姓名：行内出现「姓名」标签，取其后到行尾（去掉标签本身）
            if (f.realName == null) {
                String v = valueAfter(line, "姓名");
                if (v != null && !v.isEmpty() && v.length() <= 20) {
                    f.realName = cleanValue(v);
                }
            }
            // 学校名称：行内出现「学校名称」标签
            if (f.schoolName == null) {
                String v = valueAfter(line, "学校名称");
                if (v == null) v = valueAfter(line, "学校");
                if (v != null && !v.isEmpty() && v.length() <= 60) {
                    f.schoolName = cleanValue(v);
                }
            }
        }
        return f;
    }

    /**
     * 归一化一行：去掉中文之间、中文与数字/字母之间的空格，保留英文单词内部空格。
     * 例：「姓 名 测 试」→「姓名测试」；「四川大学锦江学院」保持。
     */
    private String normalize(String line) {
        if (line == null) return "";
        // 去掉所有空白（学信网报告是结构化标签，值多为中文/数字，去空格不会影响匹配；
        // 学校名中的英文若有空格影响有限，匹配时用模糊contains兜底）
        return line.replaceAll("\\s+", "").trim();
    }

    /** 取标签后面的值（去掉标签及可选冒号） */
    private String valueAfter(String line, String label) {
        int idx = line.indexOf(label);
        if (idx < 0) return null;
        String rest = line.substring(idx + label.length());
        // 去掉紧跟的冒号（中英文）
        rest = rest.replaceFirst("^[:：]+", "");
        return rest.trim();
    }

    /** 清洗值：去掉行首残留的标点/序号，保留中文/英文/数字 */
    private String cleanValue(String v) {
        // 去掉首尾非中英文数字字符
        return v.replaceAll("^[^\\u4e00-\\u9fa5A-Za-z0-9]+|[^\\u4e00-\\u9fa5A-Za-z0-9]+$", "").trim();
    }
}
