package com.edushare.system.dto;

public class SplashResponse {
    private String imageUrl;
    private boolean enabled;
    public SplashResponse() {}
    public SplashResponse(String imageUrl, boolean enabled) { this.imageUrl = imageUrl; this.enabled = enabled; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
