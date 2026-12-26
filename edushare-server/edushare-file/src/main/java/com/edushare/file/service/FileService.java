package com.edushare.file.service;

import com.edushare.file.dto.FileInfoResponse;
import org.springframework.web.multipart.MultipartFile;

/** 文件业务契约（FR-020 / 安全设计 9.2） */
public interface FileService {
    /** 上传文件：校验类型/大小、服务端生成存储名、计算 sha256 */
    FileInfoResponse upload(Long userId, MultipartFile file);
    /** 文件信息（需权限校验） */
    FileInfoResponse getFile(Long userId, Long fileId);
    /** 下载：返回存储路径，由 Controller 写出（下载需权限校验） */
    String resolveDownloadPath(Long userId, Long fileId);
    /** 内联预览：返回文件字节内容，由 Controller 以 inline 方式写出（App 内嵌预览用） */
    byte[] readForPreview(Long userId, Long fileId);
    /** 删除有权限删除的文件 */
    void delete(Long userId, Long fileId);
}
