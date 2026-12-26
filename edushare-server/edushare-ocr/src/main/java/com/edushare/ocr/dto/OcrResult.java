package com.edushare.ocr.dto;

import lombok.Data;

import java.util.List;

/** OCR 识别结果（统一 DTO，本地与大模型通道返回结构一致） */
@Data
public class OcrResult {
    /** 识别出的完整文本 */
    private String text;
    /** 使用的引擎：local / api */
    private String engine;
    /** 实际模型/语言标识 */
    private String model;
    /** 识别置信度（本地取 Tesseract 平均置信度 0-100，大模型无则 -1） */
    private double confidence = -1;
    /** 耗时（毫秒） */
    private long elapsedMs;
    /** 文本行（按行拆分，去空行） */
    private List<String> lines;
    /** 是否降级（auto 策略下本地失败转 api 时为 true） */
    private boolean fallback;
    /** 警告信息（如训练数据缺失、降级原因） */
    private String warning;

    public static OcrResult fail(String engine, String warning) {
        OcrResult r = new OcrResult();
        r.setEngine(engine);
        r.setText("");
        r.setWarning(warning);
        return r;
    }
}
