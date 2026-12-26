package com.edushare.security.config;

import com.edushare.common.response.Result;
import com.edushare.security.UserStatusValidator;
import com.edushare.security.context.LoginUserContext;
import com.edushare.security.jwt.JwtTokenProvider;
import com.edushare.security.session.UserSessionStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

/** JWT 鉴权过滤器：校验签名、账号状态与单端在线会话。 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String HEADER = "Authorization";
    private static final String PREFIX = "Bearer ";
    private final JwtTokenProvider tokenProvider;
    private final ObjectProvider<UserStatusValidator> statusValidatorProvider;
    private final ObjectProvider<UserSessionStore> sessionStoreProvider;
    private final ObjectMapper objectMapper;

    public JwtAuthFilter(JwtTokenProvider tokenProvider,
                         ObjectProvider<UserStatusValidator> statusValidatorProvider,
                         ObjectProvider<UserSessionStore> sessionStoreProvider,
                         ObjectMapper objectMapper) {
        this.tokenProvider = tokenProvider;
        this.statusValidatorProvider = statusValidatorProvider;
        this.sessionStoreProvider = sessionStoreProvider;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(HEADER);
        // EventSource 无法自定义 Authorization 头：SSE 端点允许 ?token= 传 JWT
        String token = null;
        if (header != null && header.startsWith(PREFIX)) {
            token = header.substring(PREFIX.length());
        } else if (request.getRequestURI().endsWith("/notifications/stream")) {
            token = request.getParameter("token");
        }
        if (token != null) {
            if (!tokenProvider.validate(token)) {
                writeUnauthorized(response, 1003, "Token 无效或已过期");
                return;
            }
            Long userId = tokenProvider.getUserId(token);
            UserStatusValidator validator = statusValidatorProvider.getIfAvailable();
            if (validator != null && !validator.isUserActive(userId)) {
                writeUnauthorized(response, 401, "账号已被禁用或不存在");
                return;
            }
            UserSessionStore store = sessionStoreProvider.getIfAvailable();
            // 多端并存：校验当前会话，真实操作自动续期（App 空闲 7 天 / Web 空闲 2 小时）。
            // SSE 长连接与前端标记的后台轮询（X-Edushare-Passive: 1）只校验不续期，避免无操作却一直在线。
            boolean passive = "1".equals(request.getHeader("X-Edushare-Passive"))
                    || request.getRequestURI().endsWith("/notifications/stream");
            if (store != null && !store.touch(userId, tokenProvider.getSessionId(token),
                    tokenProvider.getPlatform(token), !passive)) {
                writeUnauthorized(response, 1003, "登录状态已过期，请重新登录");
                return;
            }
            LoginUserContext.setUserId(userId);
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userId, null, Collections.emptyList());
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }
        try {
            chain.doFilter(request, response);
        } finally {
            LoginUserContext.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private void writeUnauthorized(HttpServletResponse response, int code, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(code, message)));
    }
}
