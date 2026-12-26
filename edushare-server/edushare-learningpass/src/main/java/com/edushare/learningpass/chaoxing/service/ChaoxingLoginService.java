package com.edushare.learningpass.chaoxing.service;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.learningpass.chaoxing.session.ChaoxingSession;
import com.edushare.learningpass.chaoxing.session.ChaoxingSessionStore;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * 学习通账号密码登录服务。
 *
 * <p>复现学习通移动端登录协议：AES-CBC 加密账号密码 → POST /fanyalogin →
 * 提取响应 Set-Cookie → 构造会话存入 {@link ChaoxingSessionStore}，供课程抓取复用。</p>
 *
 * <p>安全：账号密码仅在内存中使用，不落库、不写日志；只保留会话 Cookie（内存 TTL）。</p>
 */
@Service
public class ChaoxingLoginService {

    /** 学习通前端公开的固定传输密钥（AES key = IV，16 字节） */
    private static final String TRANSFER_KEY = "u2oh6Vu^HWe4_AES";
    private static final String LOGIN_URL = "https://passport2.chaoxing.com/fanyalogin";
    /** 与抓包一致：refer 为双重 URL 编码的 http://i.mooc.chaoxing.com */
    private static final String REFER = "http%253A%252F%252Fi.mooc.chaoxing.com";
    private static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";

    private final ChaoxingSessionStore sessionStore;

    public ChaoxingLoginService(ChaoxingSessionStore sessionStore) {
        this.sessionStore = sessionStore;
    }

    /** 登录并把会话存入当前用户的会话仓库。失败抛业务异常，不泄露学习通原始错误。 */
    public void login(Long userId, String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "账号或密码不能为空");
        }
        String unameEnc;
        String pwdEnc;
        try {
            unameEnc = encrypt(username.trim());
            pwdEnc = encrypt(password);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "登录加密失败，请稍后重试");
        }

        // 构造 form-urlencoded body（与抓包一致；密文再 URL 编码）
        String form = "fid=-1"
                + "&uname=" + urlEncode(unameEnc)
                + "&password=" + urlEncode(pwdEnc)
                + "&refer=" + REFER
                + "&t=true"
                + "&doubleFactorLogin=0"
                + "&forbidotherlogin=0"
                + "&independentId=0"
                + "&independentNameId=0";

        HttpRequest request;
        try {
            request = HttpRequest.newBuilder()
                    .uri(URI.create(LOGIN_URL))
                    .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    .header("User-Agent", USER_AGENT)
                    .header("Origin", "https://passport2.chaoxing.com")
                    .header("Referer", "https://passport2.chaoxing.com/mlogin")
                    .timeout(Duration.ofSeconds(20))
                    .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
                    .build();
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "登录请求构造失败");
        }

        HttpResponse<String> response;
        try {
            HttpClient client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .connectTimeout(Duration.ofSeconds(15))
                    .build();
            response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "学习通登录服务不可用，请稍后重试");
        }

        // 提取 Set-Cookie（多个 header 合并为 Cookie 头）
        String cookieHeader = extractCookie(response.headers().map());
        String body = response.body() == null ? "" : response.body();
        boolean success = response.statusCode() == 200
                && body.contains("\"status\":true")
                && cookieHeader != null && !cookieHeader.isBlank()
                && cookieHeader.toLowerCase().contains("uid");
        if (!success) {
            // 统一错误文案：不回传学习通原始响应，避免信息外泄
            throw new BizException(ErrorCode.LOGIN_FAILED, "学习通登录失败，请检查账号密码或稍后重试");
        }

        // 会话 Cookie 交给现有会话体系（内存 TTL、按用户隔离）；referer 用课程页地址
        ChaoxingSession session = new ChaoxingSession(
                cookieHeader, "https://mooc1-1.chaoxing.com/visit/interaction");
        sessionStore.save(userId, session);
    }

    /** AES/CBC/PKCS5Padding 加密，key=IV=TRANSFER_KEY，输出仅 ciphertext 的标准 Base64。 */
    private String encrypt(String plain) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        byte[] keyBytes = TRANSFER_KEY.getBytes(StandardCharsets.UTF_8);
        cipher.init(Cipher.ENCRYPT_MODE,
                new SecretKeySpec(keyBytes, "AES"),
                new IvParameterSpec(keyBytes));
        return Base64.getEncoder().encodeToString(cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8)));
    }

    /** 收集所有 Set-Cookie 头，保留 name=value（去掉属性段），拼成 Cookie 头。 */
    private String extractCookie(Map<String, List<String>> headers) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
            if (!"set-cookie".equalsIgnoreCase(entry.getKey())) {
                continue;
            }
            for (String raw : entry.getValue()) {
                if (raw == null || raw.isBlank()) {
                    continue;
                }
                int semi = raw.indexOf(';');
                String pair = semi > 0 ? raw.substring(0, semi) : raw;
                if (pair.isBlank()) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append("; ");
                }
                sb.append(pair.trim());
            }
        }
        return sb.toString();
    }

    private String urlEncode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
