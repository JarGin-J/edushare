package com.edushare.system.dto;

/** 保存开屏图配置请求 */
public class SplashSaveRequest {
    private String imageUrl;
    private Integer enabled;

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = enabled; }
}
