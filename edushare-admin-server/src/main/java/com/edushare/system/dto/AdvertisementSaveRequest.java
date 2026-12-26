package com.edushare.system.dto;

import lombok.Data;

/** 管理端发布/编辑广告请求 */
@Data
public class AdvertisementSaveRequest {
    private Long id;
    private String title;
    private String coverUrl;
    private String merchantName;
    private String merchantAvatarUrl;
    private String displayText;
    private String targetUrl;
    private String slot;
    private String scope;
    private Integer schoolFrequency;
    private Integer allFrequency;
    private Integer frequency;
    private Integer enabled;
    private Integer sortOrder;
}
