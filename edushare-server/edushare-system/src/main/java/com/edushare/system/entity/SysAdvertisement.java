package com.edushare.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 广告投放配置 sys_advertisement */
@Data
@TableName("sys_advertisement")
public class SysAdvertisement {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String title;
    @TableField("cover_url")
    private String coverUrl;
    @TableField("merchant_name")
    private String merchantName;
    @TableField("merchant_avatar_url")
    private String merchantAvatarUrl;
    @TableField("display_text")
    private String displayText;
    @TableField("target_url")
    private String targetUrl;
    private String slot;
    /** 显示范围：BOTH 两种模式 / SCHOOL 仅本校 / ALL 仅全校园 */
    private String scope;
    @TableField("school_frequency")
    private Integer schoolFrequency;
    @TableField("all_frequency")
    private Integer allFrequency;
    private Integer frequency;
    private Integer enabled;
    @TableField("sort_order")
    private Integer sortOrder;
    @TableField("created_by")
    private Long createdBy;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
