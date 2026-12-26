package com.edushare.learningpass.chaoxing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 学习通账号密码登录请求。
 *
 * <p>安全约定：账号密码仅用于本次登录请求，明文不落库、不写日志；
 * 后端 AES 加密后调用学习通官方登录接口，只保留会话 Cookie（内存 TTL），用完即弃。</p>
 */
@Data
public class ChaoxingLoginRequest {

    /** 学习通账号（手机号/超星号） */
    @NotBlank(message = "账号不能为空")
    private String username;

    /** 学习通密码（明文，仅内存中使用） */
    @NotBlank(message = "密码不能为空")
    private String password;
}
