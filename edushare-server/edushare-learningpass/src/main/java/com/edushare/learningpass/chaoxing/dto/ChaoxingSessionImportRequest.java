package com.edushare.learningpass.chaoxing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 导入学习通会话的请求。
 *
 * <p>安全约定（用户已授权、需求边界）：</p>
 * <ul>
 *   <li>只接收登录后的会话 Cookie，绝不接收账号密码；</li>
 *   <li>Cookie 只保存在服务端内存会话中，不落库、不写日志；</li>
 *   <li>会话按当前登录用户隔离，并设置过期时间。</li>
 * </ul>
 */
@Data
public class ChaoxingSessionImportRequest {

    /** 浏览器复制的 Cookie 头，形如 "name1=value1; name2=value2" */
    @NotBlank(message = "Cookie 不能为空")
    private String cookie;

    /** 可选：课程页面地址，作为请求 courselistdata 的 Referer */
    private String referer;
}
