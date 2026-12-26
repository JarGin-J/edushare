package com.edushare.ocr.engine;

import com.edushare.ocr.dto.OcrResult;

/** OCR 引擎统一契约：本地引擎与大模型 API 引擎实现同一接口，由服务层按策略路由。 */
public interface OcrEngine {

    /** 引擎标识：local / api */
    String name();

    /** 引擎是否可用（本地=训练数据就绪；API=已配置 Key）。不可用不抛异常，由服务层决策。 */
    boolean available();

    /**
     * 识别图片。
     *
     * @param imageBytes        原始图片字节
     * @param preprocessOverride 预处理开关覆盖（null 用引擎默认配置）
     * @param psmOverride        页面分割模式覆盖（null 用引擎默认配置）
     */
    OcrResult recognize(byte[] imageBytes, Boolean preprocessOverride, Integer psmOverride) throws Exception;
}
