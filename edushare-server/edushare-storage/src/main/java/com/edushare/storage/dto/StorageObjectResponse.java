package com.edushare.storage.dto;

import lombok.Data;

/** 上传结果 / 对象信息 */
@Data
public class StorageObjectResponse {
    private Long id;
    private String objectKey;
    private String originalName;
    private String contentType;
    private Long fileSize;
    private String sha256;
    private String backend;
    private String bizType;
    /** 访问 URL：COS 私有读时这里是签名 URL */
    private String url;
}
