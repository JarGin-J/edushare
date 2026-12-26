package com.edushare.system.dto;

import lombok.Data;

/** App 版本响应（管理端） */
@Data
public class AppReleaseResponse {
    private Long id;
    private Integer versionCode;
    private String versionName;
    private String releaseNotes;
    /** 保存的下载地址（外部直链或 objectKey） */
    private String downloadUrl;
    private Long fileSize;
    private Boolean forceUpdate;
    private Boolean isCurrent;
    private String publishedAt;
}
