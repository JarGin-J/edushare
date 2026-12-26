package com.edushare.storage.cos;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.storage.config.StorageProperties;
import com.edushare.storage.core.ObjectStorage;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 腾讯云 COS 对象存储实现（profile=cos 激活）。
 * 用 COS V5 签名 + WebClient 调 REST API，不依赖官方 SDK。
 * 密钥只在服务端，通过环境变量注入；未配置密钥时可用()=false，不阻断启动。
 */
@Component("cosObjectStorage")
public class CosObjectStorage implements ObjectStorage {

    private final StorageProperties props;
    private final CosSigner signer;
    private final WebClient webClient;

    public CosObjectStorage(StorageProperties props, CosSigner signer) {
        this.props = props;
        this.signer = signer;
        this.webClient = WebClient.builder().build();
    }

    @Override
    public String backend() { return "cos"; }

    /** 是否已配置完整的 COS 参数 */
    public boolean configured() {
        return props.getCosSecretId() != null && !props.getCosSecretId().isBlank()
                && props.getCosSecretKey() != null && !props.getCosSecretKey().isBlank()
                && props.getCosBucket() != null && !props.getCosBucket().isBlank()
                && props.getCosRegion() != null && !props.getCosRegion().isBlank();
    }

    /** REST 域名：<bucket>.cos.<region>.myqcloud.com */
    private String host() {
        if (props.getEndpointSuffix() != null && !props.getEndpointSuffix().isBlank()) {
            return props.getEndpointSuffix();
        }
        return "https://" + props.getCosBucket() + ".cos." + props.getCosRegion() + ".myqcloud.com";
    }

    private void requireConfig() {
        if (!configured()) throw new BizException(ErrorCode.STORAGE_NOT_CONFIGURED);
    }

    @Override
    public String put(String key, InputStream data, long contentLength, String contentType) throws Exception {
        requireConfig();
        byte[] bytes = data.readAllBytes();
        String auth = signer.sign(props.getCosSecretId(), props.getCosSecretKey(),
                "PUT", key, signHeaders(contentType), null, props.getSignExpireSeconds());
        String url = host() + "/" + encodePath(key);
        webClient.put().uri(url)
                .header(HttpHeaders.AUTHORIZATION, auth)
                .header(HttpHeaders.CONTENT_TYPE, contentType == null ? "application/octet-stream" : contentType)
                .bodyValue(bytes)
                .retrieve()
                .bodyToMono(Void.class)
                .block();
        return publicUrl(key);
    }

    @Override
    public byte[] get(String key) throws Exception {
        requireConfig();
        String auth = signer.sign(props.getCosSecretId(), props.getCosSecretKey(),
                "GET", key, null, null, props.getSignExpireSeconds());
        String url = host() + "/" + encodePath(key);
        return webClient.get().uri(url)
                .header(HttpHeaders.AUTHORIZATION, auth)
                .retrieve()
                .bodyToMono(byte[].class)
                .block();
    }

    @Override
    public void delete(String key) throws Exception {
        requireConfig();
        String auth = signer.sign(props.getCosSecretId(), props.getCosSecretKey(),
                "DELETE", key, null, null, props.getSignExpireSeconds());
        String url = host() + "/" + encodePath(key);
        webClient.delete().uri(url)
                .header(HttpHeaders.AUTHORIZATION, auth)
                .retrieve()
                .bodyToMono(Void.class)
                .block();
    }

    @Override
    public String signedUrl(String key, long expireSeconds) throws Exception {
        requireConfig();
        String base = props.getCosPublicBaseUrl() != null && !props.getCosPublicBaseUrl().isBlank()
                ? props.getCosPublicBaseUrl() : host();
        return signer.presignUrl(props.getCosSecretId(), props.getCosSecretKey(), base, key, expireSeconds);
    }

    @Override
    public boolean exists(String key) throws Exception {
        requireConfig();
        try {
            String auth = signer.sign(props.getCosSecretId(), props.getCosSecretKey(),
                    "HEAD", key, null, null, props.getSignExpireSeconds());
            String url = host() + "/" + encodePath(key);
            webClient.head().uri(url)
                    .header(HttpHeaders.AUTHORIZATION, auth)
                    .retrieve()
                    .bodyToMono(Void.class)
                    .block();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** 公网访问 URL（桶默认私有读则应使用 signedUrl） */
    private String publicUrl(String key) {
        String base = props.getCosPublicBaseUrl() != null && !props.getCosPublicBaseUrl().isBlank()
                ? props.getCosPublicBaseUrl() : host();
        return base + "/" + encodePath(key);
    }

    private Map<String, String> signHeaders(String contentType) {
        Map<String, String> m = new LinkedHashMap<>();
        if (contentType != null && !contentType.isBlank()) m.put("content-type", contentType);
        return m;
    }

    private String encodePath(String key) {
        String safe = key == null ? "" : key.replace("\\", "/");
        while (safe.startsWith("/")) safe = safe.substring(1);
        String[] parts = safe.split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append('/');
            sb.append(java.net.URLEncoder.encode(parts[i], StandardCharsets.UTF_8)
                    .replace("+", "%20"));
        }
        return sb.toString();
    }
}
