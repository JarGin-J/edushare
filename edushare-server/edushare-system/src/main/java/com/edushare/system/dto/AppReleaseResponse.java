package com.edushare.system.dto;

import lombok.Data;

/** App 版本响应 */
@Data
public class AppReleaseResponse {
    private Long id;
    private String appName;
    private Integer versionCode;
    private String versionName;
    private String releaseNotes;
    /** 下载地址：已重签为可下载 URL（或外部直链） */
    private String downloadUrl;
    private Long fileSize;
    /** 是否强制更新 */
    private Boolean forceUpdate;
    /** 是否当前对外发布版本 */
    private Boolean isCurrent;
    private String publishedAt;
}
