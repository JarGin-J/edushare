package com.edushare.system.dto;

import lombok.Data;

/** 应用截图（配宣传语） */
@Data
public class AppScreenshot {
    /** 图片地址：外部 URL 或上传后的 objectKey */
    private String url;
    /** 截图宣传语 */
    private String tagline;
}
