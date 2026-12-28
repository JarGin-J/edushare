package com.edushare.app.controller;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.response.Result;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.http.client.MultipartBodyBuilder;

import java.time.Duration;

/**
 * 管理端文件上传代理：管理端 /api 只代理到 B 端 8081，而存储上传接口在 C 端 8080。
 * 本接口接收文件后用 WebClient 转发到 C 端 storage/upload，并把访问 URL 返回给管理端。
 * 两端 JWT 密钥相同，管理端 token 可直接透传，由 C 端解析 userId。
 */
@Tag(name = "文件代理", description = "管理端上传文件到 C 端存储")
@RestController
@RequestMapping("/api/v1/admin/upload")
public class UploadProxyController {

    private final ObjectMapper objectMapper = new ObjectMapper();
    @Value("${edushare.core.base-url:https://api.example.com}")
    private String coreBaseUrl;

    /** 代理大文件上传的 WebClient：30s 连接超时、300s 响应超时，构造时显式绑定 CORE_BASE_URL */
    private WebClient uploadWebClient;

    @jakarta.annotation.PostConstruct
    private void initWebClient() {
        String root = (coreBaseUrl == null || coreBaseUrl.isBlank())
                ? "https://api.example.com" : coreBaseUrl.trim().replaceAll("/+$", "");
        this.uploadWebClient = WebClient.builder()
                .baseUrl(root)
                .clientConnector(new org.springframework.http.client.reactive.ReactorClientHttpConnector(
                        reactor.netty.http.client.HttpClient.create()
                                .option(io.netty.channel.ChannelOption.CONNECT_TIMEOUT_MILLIS, 30_000)
                                .responseTimeout(Duration.ofSeconds(480))))
                .build();
    }

    @Operation(summary = "上传文件（转发到 C 端存储），返回访问 URL")
    @PostMapping
    public Result<String> upload(@RequestParam("file") MultipartFile file,
                                 @RequestParam(value = "bizType", defaultValue = "other") String bizType,
                                 @RequestParam(value = "objectKeyOnly", defaultValue = "false") boolean objectKeyOnly,
                                 @RequestParam(value = "fileName", required = false) String fileName,
                                 @RequestHeader("Authorization") String authorization) {
        if (file == null || file.isEmpty()) throw new BizException(ErrorCode.BAD_REQUEST, "文件不能为空");
        try {
            MultipartBodyBuilder builder = new MultipartBodyBuilder();
            builder.part("file", new ByteArrayResource(file.getBytes()) {
                @Override public String getFilename() { return file.getOriginalFilename() == null ? "file" : file.getOriginalFilename(); }
            });
            builder.part("bizType", bizType);
            // 自定义文件名（如 APK 安装包名）透传给 C 端存储，未传则按原文件名/uuid 处理
            if (fileName != null && !fileName.isBlank()) builder.part("fileName", fileName);
            MultiValueMap<String, HttpEntity<?>> body = builder.build();

            // 透传管理端 token 给 C 端（两端 JWT 密钥相同）；不手动设 contentType，由 BodyInserters 生成带 boundary 的 multipart
            String resp = uploadWebClient
                    .post()
                    .uri("/api/v1/storage/upload")
                    .header("Authorization", authorization)
                    .body(BodyInserters.fromMultipartData(body))
                    .retrieve()
                    .bodyToMono(String.class)
                    .block(Duration.ofSeconds(480));
            if (resp == null) throw new BizException(ErrorCode.INTERNAL_ERROR, "上传服务无响应");
            JsonNode root = objectMapper.readTree(resp);
            int code = root.path("code").asInt();
            if (code != 200) throw new BizException(ErrorCode.INTERNAL_ERROR, "上传失败：" + root.path("message").asText());
            String url = root.path("data").path("url").asText(null);
            String objectKey = root.path("data").path("objectKey").asText(null);
            if (objectKeyOnly) {
                if (objectKey == null || objectKey.isBlank()) throw new BizException(ErrorCode.INTERNAL_ERROR, "上传返回无 objectKey");
                return Result.ok(objectKey);
            }
            if (url == null || url.isBlank()) throw new BizException(ErrorCode.INTERNAL_ERROR, "上传返回无地址");
            // 私有桶默认 1 小时签名会过期；重签为 30 天有效 URL 后再交给管理端保存
            String longLived = uploadWebClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/storage/resign")
                            .queryParam("url", url)
                            .queryParam("expireSeconds", 30L * 24 * 3600)
                            .build())
                    .header("Authorization", authorization)
                    .retrieve().bodyToMono(String.class).block(Duration.ofSeconds(30));
            if (longLived != null) {
                JsonNode resignRoot = objectMapper.readTree(longLived);
                if (resignRoot.path("code").asInt() == 200) {
                    String fresh = resignRoot.path("data").asText(null);
                    if (fresh != null && !fresh.isBlank()) return Result.ok(fresh);
                }
            }
            return Result.ok(url);
        } catch (BizException e) {
            throw e;
        } catch (org.springframework.web.reactive.function.client.WebClientResponseException e) {
            String body = e.getResponseBodyAsString();
            String detail = body;
            try {
                JsonNode node = objectMapper.readTree(body);
                String msg = node.path("message").asText(null);
                if (msg != null && !msg.isBlank()) detail = msg;
            } catch (Exception ignored) {
                // 非 JSON 响应（如 Nginx 413 页面）直接使用原始响应片段
            }
            if (detail != null && detail.length() > 300) detail = detail.substring(0, 300);
            throw new BizException(ErrorCode.INTERNAL_ERROR,
                    "上传失败（C 端 HTTP " + e.getStatusCode().value() + "）："
                            + (detail == null || detail.isBlank() ? e.getStatusText() : detail));
        } catch (Exception e) {
            if (isInterrupted(e)) {
                Thread.currentThread().interrupt();
                throw new BizException(ErrorCode.INTERNAL_ERROR, "上传被中断，请重试");
            }
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            throw new BizException(ErrorCode.INTERNAL_ERROR, "上传失败：" + msg);
        }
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

    @Operation(summary = "按 objectKey 换取可预览的签名 URL（管理端广告封面编辑预览）")
    @GetMapping("/resign")
    public Result<String> resign(@RequestParam("key") String key,
                                 @RequestHeader("Authorization") String authorization) {
        if (key == null || key.isBlank()) throw new BizException(ErrorCode.BAD_REQUEST, "key 不能为空");
        try {
            String resp = uploadWebClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/storage/resign")
                            .queryParam("url", key)
                            .queryParam("expireSeconds", 30L * 24 * 3600)
                            .build())
                    .header("Authorization", authorization)
                    .retrieve().bodyToMono(String.class).block(Duration.ofSeconds(30));
            if (resp == null) throw new BizException(ErrorCode.INTERNAL_ERROR, "换签服务无响应");
            JsonNode root = objectMapper.readTree(resp);
            if (root.path("code").asInt() != 200) {
                throw new BizException(ErrorCode.INTERNAL_ERROR, "换签失败：" + root.path("message").asText());
            }
            return Result.ok(root.path("data").asText(null));
        } catch (BizException e) {
            throw e;
        } catch (org.springframework.web.reactive.function.client.WebClientResponseException e) {
            String body = e.getResponseBodyAsString();
            String detail = body;
            try {
                JsonNode node = objectMapper.readTree(body);
                String msg = node.path("message").asText(null);
                if (msg != null && !msg.isBlank()) detail = msg;
            } catch (Exception ignored) {
                // 非 JSON 响应（如 Nginx 413 页面）直接使用原始响应片段
            }
            if (detail != null && detail.length() > 300) detail = detail.substring(0, 300);
            throw new BizException(ErrorCode.INTERNAL_ERROR,
                    "上传失败（C 端 HTTP " + e.getStatusCode().value() + "）："
                            + (detail == null || detail.isBlank() ? e.getStatusText() : detail));
        } catch (Exception e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            throw new BizException(ErrorCode.INTERNAL_ERROR, "换签失败：" + msg);
        }
    }
}
