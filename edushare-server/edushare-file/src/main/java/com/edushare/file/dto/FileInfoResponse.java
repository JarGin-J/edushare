package com.edushare.file.dto;

import lombok.Data;

/** GET /api/v1/files/{id} 文件信息 */
@Data
public class FileInfoResponse {
    private Long id;
    private String originalName;
    private String contentType;
    private Long fileSize;
    private String sha256;
}
