package com.edushare.app.controller.dto;

/** POST /admin/notifications/system 请求体：向用户端发送系统消息。userId 为空表示发给全部有效用户。 */
public class SendSystemMessageRequest {
    private Long userId;
    private String content;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
}
