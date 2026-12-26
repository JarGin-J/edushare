package com.edushare.storage.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/** 通用存储对象表 storage_object：文件存在 COS/本地，链接与元数据入库。 */
@Data
@TableName("storage_object")
public class StorageObject {
    @TableId(type = IdType.AUTO) private Long id;
    /** 上传者用户 ID */
    @TableField("uploader_id") private Long uploaderId;
    /** 对象 key（后端生成，防路径穿越） */
    @TableField("object_key") private String objectKey;
    /** 原始文件名 */
    @TableField("original_name") private String originalName;
    /** MIME 类型 */
    @TableField("content_type") private String contentType;
    /** 文件大小（字节） */
    @TableField("file_size") private Long fileSize;
    /** SHA256 摘要 */
    private String sha256;
    /** 存储后端：local / cos */
    private String backend;
    /** 业务场景：avatar / course_intro / note_file / other */
    @TableField("biz_type") private String bizType;
    /** 公开访问 URL（COS 私有读时为空，用签名 URL） */
    @TableField("public_url") private String publicUrl;
    /** 逻辑删除 */
    private Integer deleted;
    @TableField("created_at") private LocalDateTime createdAt;
}
