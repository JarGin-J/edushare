package com.edushare.system.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 面向 Web/APP 的广告投放配置（隐藏管理字段，保留瀑布流与广告页全部展示字段） */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdvertisementResponse {
    private Long id;
    private String slot;
    private String scope;
    private String title;
    private String coverUrl;
    private String merchantName;
    private String merchantAvatarUrl;
    private String displayText;
    private String targetUrl;
    private Integer frequency;
}
