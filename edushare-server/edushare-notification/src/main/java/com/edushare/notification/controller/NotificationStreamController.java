package com.edushare.notification.controller;

import com.edushare.notification.push.NotificationPushSender;
import com.edushare.security.context.LoginUserContext;
import com.edushare.security.jwt.JwtTokenProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** 站内消息实时推送（SSE）：登录后长连接，收到新消息立刻推送给在线客户端。 */
@Tag(name = "站内消息推送", description = "SSE 实时通知")
@RestController
@RequestMapping("/api/v1")
public class NotificationStreamController {

    private final NotificationPushSender pushSender;
    private final JwtTokenProvider jwtTokenProvider;

    public NotificationStreamController(NotificationPushSender pushSender, JwtTokenProvider jwtTokenProvider) {
        this.pushSender = pushSender;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Operation(summary = "订阅站内消息实时推送")
    // 不限制 produces：部分客户端/代理不带 Accept: text/event-stream，
    // 严格 produces 会导致请求匹配不到 handler 而返回 404（No static resource）。
    // SseEmitter 自身按 SSE 格式输出 data: 帧，无需依赖 produces 协商。
    @GetMapping(value = "/notifications/stream")
    public SseEmitter stream() {
        SseEmitter emitter = new SseEmitter(com.edushare.notification.push.SseNotificationPushService.timeout());
        // 用当前 token 的 sid 区分同一账号的多端 SSE 连接，避免后登录端把旧端顶掉
        String token = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes() == null
                ? null : ((org.springframework.web.context.request.ServletRequestAttributes)
                        org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()).getRequest().getHeader("Authorization");
        String sid = null;
        if (token != null && token.startsWith("Bearer ")) {
            sid = jwtTokenProvider.getSessionId(token.substring(7));
        } else {
            String queryToken = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes() == null
                    ? null : ((org.springframework.web.context.request.ServletRequestAttributes)
                            org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()).getRequest().getParameter("token");
            if (queryToken != null) sid = jwtTokenProvider.getSessionId(queryToken);
        }
        pushSender.subscribe(LoginUserContext.getUserId(), sid, emitter);
        return emitter;
    }
}
