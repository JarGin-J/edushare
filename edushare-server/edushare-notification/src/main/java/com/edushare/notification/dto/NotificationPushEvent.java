package com.edushare.notification.dto;

import lombok.Data;

/** 站内消息实时推送载荷（SSE data 字段）。接收者 userId 由服务端连接表区分，不放进载荷。 */
@Data
public class NotificationPushEvent {
    private Long notificationId;
    private Long noteId;
    private String noteTitle;
    private Long actorId;
    private String actorName;
    private String commentContent;
    /** COMMENT（插眼笔记有新评论）/ PUBLISH（关注用户发布新笔记） */
    private String type;
    private String createdAt;
    /** KICK_OUT 专用字段：账户名、登录 IP、登录时间、被踢原因 */
    private String accountName;
    private String loginIp;
    private String loginTime;
    private String kickReason;
    /** KICK_OUT 专用：仅投递给被挤下线的旧会话，避免刚登录的新会话也收到弹窗 */
    private String targetSessionId;

    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public String getLoginIp() { return loginIp; }
    public void setLoginIp(String loginIp) { this.loginIp = loginIp; }
    public String getLoginTime() { return loginTime; }
    public void setLoginTime(String loginTime) { this.loginTime = loginTime; }
    public String getKickReason() { return kickReason; }
    public void setKickReason(String kickReason) { this.kickReason = kickReason; }
    public String getTargetSessionId() { return targetSessionId; }
    public void setTargetSessionId(String targetSessionId) { this.targetSessionId = targetSessionId; }
}
