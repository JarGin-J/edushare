package com.edushare.app.controller.dto;

import java.time.LocalDateTime;

/** B 端用户管理列表项：不含 password 等敏感字段。 */
public class AdminUserDto {

    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private String role;
    private String certStatus;
    private String certRealName;
    private Long certSchoolId;
    private Integer status;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }

    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getCertStatus() { return certStatus; }
    public void setCertStatus(String certStatus) { this.certStatus = certStatus; }

    public String getCertRealName() { return certRealName; }
    public void setCertRealName(String certRealName) { this.certRealName = certRealName; }

    public Long getCertSchoolId() { return certSchoolId; }
    public void setCertSchoolId(Long certSchoolId) { this.certSchoolId = certSchoolId; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
