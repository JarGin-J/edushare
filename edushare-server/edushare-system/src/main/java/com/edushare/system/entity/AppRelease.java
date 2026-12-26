package com.edushare.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** App 版本发布与更新日志 app_release */
@Data
@TableName("app_release")
public class AppRelease {
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 版本号（整数，与 Android versionCode 比较） */
    @TableField("version_code")
    private Integer versionCode;
    @TableField("version_name")
    private String versionName;
    @TableField("release_notes")
    private String releaseNotes;
    /** 下载地址：外部直链 URL，或上传 APK 后保存的 objectKey */
    @TableField("download_url")
    private String downloadUrl;
    @TableField("file_size")
    private Long fileSize;
    @TableField("force_update")
    private Integer forceUpdate;
    @TableField("is_current")
    private Integer isCurrent;
    @TableField("published_at")
    private LocalDateTime publishedAt;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
