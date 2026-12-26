package com.edushare.system.dto;

/** 头像 AI 审核请求事件：system 发布，system 的异步审核服务监听执行。 */
public class AvatarReviewRequestedEvent {
    private final Long userId;
    private final String imageUrl;
    private final Long storageObjectId;
    public AvatarReviewRequestedEvent(Long userId, String imageUrl, Long storageObjectId) {
        this.userId = userId;
        this.imageUrl = imageUrl;
        this.storageObjectId = storageObjectId;
    }
    public Long getUserId() { return userId; }
    public String getImageUrl() { return imageUrl; }
    public Long getStorageObjectId() { return storageObjectId; }
}
