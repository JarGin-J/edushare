package com.edushare.storage.cos;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.storage.config.StorageProperties;
import com.edushare.storage.core.ObjectStorage;
import io.netty.channel.ChannelOption;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 腾讯云 COS 对象存储实现（profile=cos 激活）。
 * 用 COS V5 签名 + WebClient 调 REST API，不依赖官方 SDK。
 * 密钥只在服务端，通过环境变量注入；未配置密钥时可用()=false，不阻断启动。
 * 默认通过自定义访问域名（endpoint-suffix，如 https://cos.example.com）上传/访问；
 * 上传时如自定义域名网络异常/超时，会自动回退到 COS 默认源站域名重试（对象仍在同一存储桶）。
 */
@Slf4j
@Component("cosObjectStorage")
public class CosObjectStorage implements ObjectStorage {

    /** 短请求（HEAD/DELETE）等待上限 */
    private static final Duration SHORT_TIMEOUT = Duration.ofSeconds(30);
    /** 连接超时（毫秒） */
    private static final int CONNECT_TIMEOUT_MILLIS = 10_000;
    /** 单次 PUT 等待上限：实测服务器到 COS 出口约 132KB/s，50MB 需约 390s，留足余量 */
    private static final Duration PUT_TIMEOUT = Duration.ofSeconds(480);

    private final StorageProperties props;
    private final CosSigner signer;
    private final WebClient webClient;

    public CosObjectStorage(StorageProperties props, CosSigner signer) {
        this.props = props;
        this.signer = signer;
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MILLIS)
                // 出口带宽受限时 50MB 上传可能超过 390s，HTTP 响应超时留 60s 余量
                .responseTimeout(PUT_TIMEOUT.plusSeconds(60));
        this.webClient = WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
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

    /** COS 默认源站域名：<bucket>.cos.<region>.myqcloud.com */
    private String defaultHost() {
        return "https://" + props.getCosBucket() + ".cos." + props.getCosRegion() + ".myqcloud.com";
    }

    /** REST 域名：优先自定义访问域名（endpoint-suffix），否则 COS 默认源站域名 */
    private String host() {
        if (props.getEndpointSuffix() != null && !props.getEndpointSuffix().isBlank()) {
            return props.getEndpointSuffix().replaceAll("/+$", "");
        }
        return defaultHost();
    }

    /** 签名 URL / 公网 URL 使用的基础域名（public-base-url 优先） */
    private String publicBase() {
        if (props.getCosPublicBaseUrl() != null && !props.getCosPublicBaseUrl().isBlank()) {
            return props.getCosPublicBaseUrl().replaceAll("/+$", "");
        }
        return host();
    }

    private void requireConfig() {
        if (!configured()) throw new BizException(ErrorCode.STORAGE_NOT_CONFIGURED);
    }

    @Override
    public String put(String key, InputStream data, long contentLength, String contentType) throws Exception {
        requireConfig();
        byte[] bytes = data.readAllBytes();
        String primaryHost = host();
        String fallbackHost = defaultHost();
        try {
            putToHost(primaryHost, key, bytes, contentType, PUT_TIMEOUT);
        } catch (Exception e) {
            if (isInterrupted(e)) {
                Thread.currentThread().interrupt();
                log.error("上传 COS 被中断，key={}", key, e);
                throw new BizException(ErrorCode.STORAGE_UPLOAD_FAILED, "文件上传被中断，请重试");
            }
            // 自定义域名与默认源站通常解析到同一组 COS IP，读取/写入超时回退只会翻倍耗时；
            // 仅在连接阶段失败（不可达/拒绝）时回退默认源站域名。
            if (isConnectionFailure(e) && !primaryHost.equals(fallbackHost)) {
                log.warn("连接自定义域名失败，回退 COS 默认源站域名重试，primary={} fallback={} key={} err={}",
                        primaryHost, fallbackHost, key, e.getMessage());
                try {
                    putToHost(fallbackHost, key, bytes, contentType, PUT_TIMEOUT);
                } catch (Exception fe) {
                    if (isInterrupted(fe)) {
                        Thread.currentThread().interrupt();
                        throw new BizException(ErrorCode.STORAGE_UPLOAD_FAILED, "文件上传被中断，请重试");
                    }
                    throw translateUploadFailure(fe);
                }
            }
            throw translateUploadFailure(e);
        }
        return publicUrl(key);
    }

    private void putToHost(String baseHost, String key, byte[] bytes, String contentType, Duration timeout) throws Exception {
        String auth = signer.sign(props.getCosSecretId(), props.getCosSecretKey(),
                "PUT", key, signHeaders(contentType), null, props.getSignExpireSeconds());
        String url = baseHost + "/" + encodePath(key);
        webClient.put().uri(url)
                .header(HttpHeaders.AUTHORIZATION, auth)
                .header(HttpHeaders.CONTENT_TYPE, contentType == null ? "application/octet-stream" : contentType)
                .bodyValue(bytes)
                .retrieve()
                .bodyToMono(Void.class)
                .block(timeout);
    }

    /** 仅连接阶段失败才值得回退默认源站域名；读取/写入超时回退无收益 */
    private boolean isConnectionFailure(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof java.net.ConnectException
                    || current instanceof java.net.UnknownHostException
                    || current instanceof io.netty.channel.ConnectTimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    /** 输出带宽受限导致的超时给出可读提示，其余异常原样抛出由 StorageService 包装 */
    private Exception translateUploadFailure(Exception e) {
        Throwable current = e;
        while (current != null) {
            String msg = current.getMessage();
            if (current instanceof java.util.concurrent.TimeoutException
                    || current instanceof io.netty.handler.timeout.ReadTimeoutException
                    || (msg != null && (msg.toLowerCase(java.util.Locale.ROOT).contains("timed out")
                        || msg.toLowerCase(java.util.Locale.ROOT).contains("timeout")))) {
                return new BizException(ErrorCode.STORAGE_UPLOAD_FAILED,
                        "上传对象存储超时，请检查服务器到 COS 的出口带宽或稍后重试");
            }
            current = current.getCause();
        }
        return e;
    }

    /** Reactor block() 会把 InterruptedException 包在 ReactiveException 中，需要沿 cause 链识别 */
    private boolean isInterrupted(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof InterruptedException) return true;
            current = current.getCause();
        }
        return Thread.currentThread().isInterrupted();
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
                .block(PUT_TIMEOUT);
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
                .block(SHORT_TIMEOUT);
    }

    @Override
    public String signedUrl(String key, long expireSeconds) throws Exception {
        requireConfig();
        return signer.presignUrl(props.getCosSecretId(), props.getCosSecretKey(), publicBase(), key, expireSeconds);
    }

    @Override
    public boolean exists(String key) throws Exception {
        requireConfig();
        String auth = signer.sign(props.getCosSecretId(), props.getCosSecretKey(),
                "HEAD", key, null, null, props.getSignExpireSeconds());
        String url = host() + "/" + encodePath(key);
        try {
            webClient.head().uri(url)
                    .header(HttpHeaders.AUTHORIZATION, auth)
                    .retrieve()
                    .bodyToMono(Void.class)
                    .block(SHORT_TIMEOUT);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** 公网访问 URL（桶默认私有读则应使用 signedUrl） */
    private String publicUrl(String key) {
        return publicBase() + "/" + encodePath(key);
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
