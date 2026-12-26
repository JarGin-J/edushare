package com.edushare.ocr.dto;

import lombok.Data;

/**
 * OCR 识别请求。
 * 支持两种图片来源二选一：
 *  1) imageBase64：客户端直接上传图片 base64（可带 data:image/...;base64, 前缀）
 *  2) fileId：复用智学汇文件模块已上传的图片文件 ID
 * engine 可覆盖全局默认策略：local / api / auto，空表示用全局默认。
 */
@Data
public class OcrRequest {
    private String imageBase64;
    private Long fileId;
    private String engine;
    /** 是否强制预处理，null 表示用全局默认 */
    private Boolean preprocess;
    /** 页面分割模式覆盖（3 全自动 / 6 单块 / 11 稀疏文本），null 用全局默认 */
    private Integer psm;
}
