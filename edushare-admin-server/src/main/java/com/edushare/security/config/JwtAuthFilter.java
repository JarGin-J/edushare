package com.edushare.security.config;

import com.edushare.common.response.Result;
import com.edushare.security.context.LoginUserContext;
import com.edushare.security.UserStatusValidator;
import com.edushare.security.jwt.JwtTokenProvider;
import org.springframework.beans.factory.ObjectProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

/**
 * JWT 认证过滤器：从 Authorization: Bearer &lt;token&gt; 解析用户 ID。
 * 白名单路径（注册/登录/文档）由 SecurityConfig 放行，不进入此过滤器的校验分支。
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String HEADER = "Authorization";
    private static final String PREFIX = "Bearer ";

    private final JwtTokenProvider tokenProvider;
    private final ObjectProvider<UserStatusValidator> statusValidatorProvider;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public JwtAuthFilter(JwtTokenProvider tokenProvider,
                         ObjectProvider<UserStatusValidator> statusValidatorProvider) {
        this.tokenProvider = tokenProvider;
        this.statusValidatorProvider = statusValidatorProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(HEADER);
        if (header != null && header.startsWith(PREFIX)) {
            String token = header.substring(PREFIX.length());
            if (!tokenProvider.validate(token)) {
                writeUnauthorized(response, "Token 无效或已过期");
                return;
            }
            Long userId = tokenProvider.getUserId(token);
            UserStatusValidator validator = statusValidatorProvider.getIfAvailable();
            if (validator != null && !validator.isUserActive(userId)) {
                writeUnauthorized(response, "账号已被禁用或不存在");
                return;
            }
            LoginUserContext.setUserId(userId);
            // 同步写入 SecurityContext，否则 .authenticated() 判定为空 → 403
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

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(401, message)));
    }
}
