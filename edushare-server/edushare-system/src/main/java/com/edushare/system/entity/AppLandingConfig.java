package com.edushare.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** App 宣传页（落地页）配置 app_landing_config */
@Data
@TableName("app_landing_config")
public class AppLandingConfig {
    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("config_key")
    private String configKey;
    @TableField("app_name")
    private String appName;
    private String tagline;
    private String intro;
    @TableField("developer_team")
    private String developerTeam;
    @TableField("web_url")
    private String webUrl;
    /** 应用截图 JSON 数组：[{"url":"图片地址或objectKey","tagline":"宣传语"}] */
    @TableField("screenshots_json")
    private String screenshotsJson;
    @TableField("updated_by")
    private Long updatedBy;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
