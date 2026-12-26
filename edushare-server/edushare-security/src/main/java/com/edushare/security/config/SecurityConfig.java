package com.edushare.security.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Spring Security 配置：无状态 JWT 认证。
 * 放行注册/登录与 OpenAPI 文档；其余请求需携带有效 Bearer Token。
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** 允许跨域的前端来源（逗号分隔，支持通配模式）；默认 * 兼容所有现有来源，可用环境变量 EDUSHARE_CORS_ORIGINS 收紧 */
    @Value("${edushare.cors.allowed-origin-patterns:*}")
    private String allowedOriginPatterns;

    private static final String[] WHITE_LIST = {
            "/api/v1/auth/register",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/api/v1/app-config/splash",
            "/api/v1/app-release/**",
            "/api/v1/advertisements",
            "/api/v1/public/share/**",
            "/api/v1/public/cert-image/**",
            "/api/v1/storage/public-resign",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/error"
    };

    private final JwtAuthFilter jwtAuthFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(WHITE_LIST).permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * 全局 CORS：放行用户端网页（https://www.example.com）与管理端网页（https://admin.example.com）
     * 跨域访问 C 端 API（https://api.example.com，Nginx 反代 8080）。
     * 允许来源由 edushare.cors.allowed-origin-patterns 配置（逗号分隔，默认 * 兼容旧 IP 与本地开发），
     * 配合 allowCredentials 兼容 Authorization Bearer Token、上传与 SSE withCredentials。
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        List<String> origins = new ArrayList<>();
        if (allowedOriginPatterns != null) {
            for (String origin : allowedOriginPatterns.split(",")) {
                if (origin != null && !origin.trim().isEmpty()) origins.add(origin.trim());
            }
        }
        if (origins.isEmpty()) origins.add("*");
        config.setAllowedOriginPatterns(origins);
        config.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        config.setAllowedHeaders(Arrays.asList("*"));
        config.setExposedHeaders(Arrays.asList("Authorization", "Content-Disposition"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
