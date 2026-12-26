package com.edushare.system.dto;

/** 开屏图响应：返回图片 URL 与是否启用 */
public class SplashResponse {
    private String imageUrl;
    private boolean enabled;

    public SplashResponse() {}
    public SplashResponse(String imageUrl, boolean enabled) {
        this.imageUrl = imageUrl;
        this.enabled = enabled;
    }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
