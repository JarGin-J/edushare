package com.edushare.ocr.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * OCR 配置：本地 Tess4J 模型 + 大模型视觉 API 双通道。
 * 所有属性都带默认值，确保未配置时应用也能正常启动（引擎不可用时优雅降级，不阻断启动）。
 */
@Component
public class OcrProperties {

    /** 默认引擎策略：local 本地 / api 大模型 / auto 本地优先失败降级 api */
    @Value("${edushare.ocr.engine:local}")
    private String engine;

    /** Tesseract 训练数据目录（含 chi_sim.traineddata / eng.traineddata 等） */
    @Value("${edushare.ocr.tessdata-path:./tessdata}")
    private String tessdataPath;

    /** 识别语言，Tesseract 多语言用 + 连接，如 chi_sim+eng */
    @Value("${edushare.ocr.language:chi_sim+eng}")
    private String language;

    /** OCR 引擎模式：0 传统 / 1 LSTM / 2 混合 / 3 默认自动 */
    @Value("${edushare.ocr.oem:3}")
    private int oem;

    /** 页面分割模式：3 自动 / 6 单块文本 / 7 单行 / 11 稀疏文本 */
    @Value("${edushare.ocr.psm:6}")
    private int psm;

    /** 预处理缩放倍数（放大可显著提升小字识别率），1.0 表示不缩放 */
    @Value("${edushare.ocr.scale:2.0}")
    private double scale;

    /** 是否启用预处理（灰度+Otsu 二值化+缩放） */
    @Value("${edushare.ocr.preprocess:true}")
    private boolean preprocess;

    /** 单张图片最大字节数（MB） */
    @Value("${edushare.ocr.max-image-mb:10}")
    private int maxImageMb;

    /** 大模型 API 是否启用（未启用时 engine=api 会明确报错，不静默走本地） */
    @Value("${edushare.ocr.api.enabled:false}")
    private boolean apiEnabled;

    /** 视觉模型 API 地址（OpenAI 兼容 /chat/completions） */
    @Value("${edushare.ocr.api.base-url:https://api.openai.com/v1}")
    private String apiBaseUrl;

    /** 视觉模型 API Key（只在服务端，不写入仓库） */
    @Value("${edushare.ocr.api.api-key:}")
    private String apiKey;

    /** 视觉模型名称（需支持图片输入） */
    @Value("${edushare.ocr.api.model:gpt-4o-mini}")
    private String apiModel;

    /** API 调用超时（秒） */
    @Value("${edushare.ocr.api.timeout-seconds:60}")
    private int apiTimeoutSeconds;

    public String getEngine() { return engine; }
    public String getTessdataPath() { return tessdataPath; }
    public String getLanguage() { return language; }
    public int getOem() { return oem; }
    public int getPsm() { return psm; }
    public double getScale() { return scale; }
    public boolean isPreprocess() { return preprocess; }
    public int getMaxImageMb() { return maxImageMb; }
    public boolean isApiEnabled() { return apiEnabled; }
    public String getApiBaseUrl() { return apiBaseUrl; }
    public String getApiKey() { return apiKey; }
    public String getApiModel() { return apiModel; }
    public int getApiTimeoutSeconds() { return apiTimeoutSeconds; }

    /** 规范化引擎策略：local / api / auto，非法值回落 local */
    public String normalizedEngine() {
        String e = engine == null ? "" : engine.trim().toLowerCase();
        if ("api".equals(e) || "auto".equals(e)) return e;
        return "local";
    }
}
