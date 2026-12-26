package com.edushare.storage.cos;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * 腾讯云 COS 签名 v5（HMAC-SHA1）实现，零 SDK 依赖。
 * 参考官方文档：https://cloud.tencent.com/document/product/436/7778
 *
 * 签名格式：
 * q-sign-algorithm=sha1&q-ak=AK&q-sign-time=start;end&q-key-time=start;end
 * &q-header-list=...&q-url-param-list=...&q-signature=...
 */
@Component
public class CosSigner {

    private static final String SIGN_ALGORITHM = "sha1";

    /** 生成 Authorization 头。
     * @param secretId  SecretId
     * @param secretKey SecretKey
     * @param method    HTTP 方法（GET/PUT/DELETE）
     * @param key       对象 key（不含 bucket）
     * @param headers   需要签名的请求头（小写 key）
     * @param params    需要签名的 URL 参数
     * @param expireSeconds 有效期秒数
     */
    public String sign(String secretId, String secretKey, String method, String key,
                       Map<String, String> headers, Map<String, String> params, long expireSeconds) {
        long now = System.currentTimeMillis() / 1000L;
        long start = now - 60; // 提前 60 秒，避免时钟偏差
        long end = now + expireSeconds;
        String keyTime = start + ";" + end;

        // SignKey = HMAC-SHA1(SecretKey, KeyTime)
        String signKey = hmacSha1(secretKey, keyTime);

        // UriPathname：以 / 开头，key 需 URL 编码每段但保留 /
        String uriPathname = "/" + encodeKeyPath(key);

        // HttpString = method\n uri\n params\n headers\n
        String paramStr = formatPairs(params);
        String headerStr = formatPairs(headers);
        String httpString = method.toLowerCase(Locale.ROOT) + "\n"
                + uriPathname + "\n"
                + paramStr + "\n"
                + headerStr + "\n";

        // StringToSign = sha1\n signTime\n sha1(HttpString)\n
        String httpSha1 = sha1(httpString);
        String stringToSign = SIGN_ALGORITHM + "\n" + keyTime + "\n" + httpSha1 + "\n";

        // Signature = HMAC-SHA1(SignKey, StringToSign)
        String signature = hmacSha1(signKey, stringToSign);

        return "q-sign-algorithm=" + SIGN_ALGORITHM
                + "&q-ak=" + secretId
                + "&q-sign-time=" + keyTime
                + "&q-key-time=" + keyTime
                + "&q-header-list=" + joinKeys(headers)
                + "&q-url-param-list=" + joinKeys(params)
                + "&q-signature=" + signature;
    }

    /** 生成预签名 URL（用于GET下载）*/
    public String presignUrl(String secretId, String secretKey, String host, String key, long expireSeconds) {
        long now = System.currentTimeMillis() / 1000L;
        String start = String.valueOf(now - 60), end = String.valueOf(now + expireSeconds);
        String keyTime = start + ";" + end;
        String signKey = hmacSha1(secretKey, keyTime);

        String uriPathname = "/" + encodeKeyPath(key);
        String httpString = "get\n" + uriPathname + "\n\n\n";
        String stringToSign = SIGN_ALGORITHM + "\n" + keyTime + "\n" + sha1(httpString) + "\n";
        String signature = hmacSha1(signKey, stringToSign);

        String auth = "q-sign-algorithm=" + SIGN_ALGORITHM
                + "&q-ak=" + secretId
                + "&q-sign-time=" + keyTime
                + "&q-key-time=" + keyTime
                + "&q-header-list=&q-url-param-list="
                + "&q-signature=" + signature;
        String sep = host.contains("?") ? "&" : "?";
        return host + uriPathname + sep + auth;
    }

    /** key 路径编码：每段单独 URL 编码，保留 / */
    private String encodeKeyPath(String key) {
        String safe = key == null ? "" : key.replace("\\", "/");
        while (safe.startsWith("/")) safe = safe.substring(1);
        String[] parts = safe.split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append('/');
            sb.append(urlEncode(parts[i]));
        }
        return sb.toString();
    }

    /** 格式化 kv：key 小写并按字典序，urlencode(key)=urlencode(value)，用 & 连接 */
    private String formatPairs(Map<String, String> map) {
        if (map == null || map.isEmpty()) return "";
        TreeMap<String, String> sorted = new TreeMap<>();
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (e.getKey() == null) continue;
            sorted.put(e.getKey().toLowerCase(Locale.ROOT), e.getValue() == null ? "" : e.getValue());
        }
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> e : sorted.entrySet()) {
            if (!first) sb.append('&');
            first = false;
            sb.append(urlEncode(e.getKey())).append('=').append(urlEncode(e.getValue()));
        }
        return sb.toString();
    }

    private String joinKeys(Map<String, String> map) {
        if (map == null || map.isEmpty()) return "";
        TreeSet<String> keys = new TreeSet<>();
        for (String k : map.keySet()) if (k != null) keys.add(k.toLowerCase(Locale.ROOT));
        return String.join(";", keys);
    }

    private String urlEncode(String s) {
        try {
            return java.net.URLEncoder.encode(s, StandardCharsets.UTF_8.name())
                    .replace("+", "%20").replace("*", "%2A").replace("%7E", "~");
        } catch (Exception e) {
            return s;
        }
    }

    private String hmacSha1(String key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
            byte[] bytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return toHex(bytes);
        } catch (Exception e) {
            throw new IllegalStateException("HMAC-SHA1 计算失败", e);
        }
    }

    private String sha1(String data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            return toHex(md.digest(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-1 计算失败", e);
        }
    }

    private String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b & 0xFF));
        }
        return sb.toString();
    }
}
