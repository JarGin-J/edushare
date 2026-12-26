package com.edushare.system.dto;

/** 单端在线挤下线事件：system 发布，notification 监听并生成 SYSTEM 站内信+推送。 */
public class UserKickedOutEvent {
    private final Long userId;
    private final String username;
    private final String platform;
    private final String ip;
    private final String kickTime;
    private final String reason;
    private final String oldSessionId;

    public UserKickedOutEvent(Long userId, String username, String platform,
                              String ip, String kickTime, String reason, String oldSessionId) {
        this.userId = userId;
        this.username = username;
        this.platform = platform;
        this.ip = ip;
        this.kickTime = kickTime;
        this.reason = reason;
        this.oldSessionId = oldSessionId;
    }

    public Long getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getPlatform() { return platform; }
    public String getIp() { return ip; }
    public String getKickTime() { return kickTime; }
    public String getReason() { return reason; }
    public String getOldSessionId() { return oldSessionId; }
}
