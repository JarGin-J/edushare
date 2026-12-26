package com.edushare.system.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 登录请求 POST /api/v1/auth/login */
@Data
public class LoginRequest {

    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;
    /** 登录端：WEB / APP，用于挤下线通知文案；旧客户端缺省时兼容 */
    private String platform;
    /** 设备标识：同一设备重新登录不触发「另一设备登录」下线提醒（旧客户端缺省时兼容） */
    private String deviceId;
}
