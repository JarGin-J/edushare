package com.edushare.file.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 文件记录表 sys_file（大文件不入库，仅存元数据与存储路径） */
@Data
@TableName("sys_file")
public class SysFile {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("uploader_id") private Long uploaderId;
    @TableField("original_name") private String originalName;
    @TableField("storage_key") private String storageKey;
    @TableField("content_type") private String contentType;
    @TableField("file_size") private Long fileSize;
    private String sha256;
    @TableField("created_at") private LocalDateTime createdAt;
}
