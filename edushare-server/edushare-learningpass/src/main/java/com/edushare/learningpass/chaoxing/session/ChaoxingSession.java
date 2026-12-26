package com.edushare.learningpass.chaoxing.session;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;

/**
 * 单个学习通会话：一个 HttpClient + 一个 CookieManager，登录与课程请求共用同一会话，不重复登录。
 *
 * <p>安全约定：只接收登录后的会话 Cookie，不接收账号密码；Cookie 只在内存会话中，不落库、不写日志。</p>
 */
public class ChaoxingSession {

    /** 用于把导入的 Cookie 绑定到正确域名的基准 URI */
    private static final URI BASE_URI = URI.create("https://mooc1-1.chaoxing.com/");

    private final CookieManager cookieManager;
    private final HttpClient httpClient;
    private final String referer;
    private final String rawCookieHeader;
    private final long createdAt;
    private volatile long lastAccess;

    /**
     * @param cookieHeader 浏览器复制的 Cookie 头，形如 "name1=value1; name2=value2"
     * @param referer      课程页面地址（作为 courselistdata 的 Referer），可为空
     */
    public ChaoxingSession(String cookieHeader, String referer) {
        this.cookieManager = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        this.httpClient = HttpClient.newBuilder()
                .cookieHandler(cookieManager)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(15))
                .build();
        this.referer = (referer == null || referer.isBlank())
                ? "https://mooc1-1.chaoxing.com/visit/interaction" : referer;
        // 保留浏览器原始 Cookie 头：请求课程时原样发送，避免 HttpCookie 重建丢失特殊字符/HttpOnly Cookie。
        this.rawCookieHeader = cookieHeader == null ? "" : cookieHeader.trim();
        this.createdAt = System.currentTimeMillis();
        this.lastAccess = this.createdAt;
        importCookies(cookieHeader);
    }

    /** 把 Cookie 头解析为 HttpCookie 并放入本会话的 CookieStore（仅绑定 .chaoxing.com 域） */
    private void importCookies(String cookieHeader) {
        if (cookieHeader == null || cookieHeader.isBlank()) {
            return;
        }
        for (String part : cookieHeader.split(";")) {
            String item = part.trim();
            if (item.isEmpty()) {
                continue;
            }
            int idx = item.indexOf('=');
            if (idx <= 0) {
                continue;
            }
            String name = item.substring(0, idx).trim();
            String value = item.substring(idx + 1).trim();
            try {
                HttpCookie cookie = new HttpCookie(name, value);
                cookie.setDomain(".chaoxing.com");
                cookie.setPath("/");
                cookieManager.getCookieStore().add(BASE_URI, cookie);
            } catch (IllegalArgumentException ignored) {
                // 非法 Cookie 名称（含分隔符等）直接跳过，不影响其余 Cookie
            }
        }
    }

    public HttpClient getHttpClient() {
        touch();
        return httpClient;
    }

    public CookieManager getCookieManager() {
        return cookieManager;
    }

    public String getReferer() {
        return referer;
    }

    /** 浏览器原始 Cookie 头（原样发送，不经过 HttpCookie 重建）。 */
    public String getRawCookieHeader() {
        return rawCookieHeader;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    /** 会话是否因长时间未访问而过期 */
    public boolean isExpired(long ttlMillis) {
        return System.currentTimeMillis() - lastAccess > ttlMillis;
    }

    /** 刷新最后访问时间 */
    public void touch() {
        this.lastAccess = System.currentTimeMillis();
    }
}
