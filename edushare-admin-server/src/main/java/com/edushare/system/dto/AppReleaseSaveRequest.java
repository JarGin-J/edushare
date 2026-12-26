package com.edushare.system.dto;

import lombok.Data;

/** App 版本发布/编辑请求 */
@Data
public class AppReleaseSaveRequest {
    /** 为空表示新建，否则编辑 */
    private Long id;
    private Integer versionCode;
    private String versionName;
    private String releaseNotes;
    /** 外部直链 URL 或上传 APK 后返回的 objectKey */
    private String downloadUrl;
    private Long fileSize;
    private Boolean forceUpdate;
    /** 是否设为当前对外发布版本 */
    private Boolean isCurrent;
}
