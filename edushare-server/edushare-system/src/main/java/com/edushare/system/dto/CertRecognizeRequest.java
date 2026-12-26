package com.edushare.system.dto;

import lombok.Data;

/** 学籍报告识别请求：上传学信网学籍在线报告图片 base64 */
@Data
public class CertRecognizeRequest {
    /** 图片 base64（可带 data:image/...;base64, 前缀） */
    private String imageBase64;
}
