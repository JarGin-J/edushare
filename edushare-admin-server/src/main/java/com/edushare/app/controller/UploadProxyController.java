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

    @Value("${edushare.core.base-url:http://127.0.0.1:8080}")
    private String coreBaseUrl;

    @Operation(summary = "上传文件（转发到 C 端存储），返回访问 URL")
    @PostMapping
    public Result<String> upload(@RequestParam("file") MultipartFile file,
                                 @RequestParam(value = "bizType", defaultValue = "other") String bizType,
                                 @RequestParam(value = "objectKeyOnly", defaultValue = "false") boolean objectKeyOnly,
                                 @RequestHeader("Authorization") String authorization) {
        if (file == null || file.isEmpty()) throw new BizException(ErrorCode.BAD_REQUEST, "文件不能为空");
        try {
            MultipartBodyBuilder builder = new MultipartBodyBuilder();
            builder.part("file", new ByteArrayResource(file.getBytes()) {
                @Override public String getFilename() { return file.getOriginalFilename() == null ? "file" : file.getOriginalFilename(); }
            });
            builder.part("bizType", bizType);
            MultiValueMap<String, HttpEntity<?>> body = builder.build();

            // 透传管理端 token 给 C 端（两端 JWT 密钥相同）；不手动设 contentType，由 BodyInserters 生成带 boundary 的 multipart
            String resp = WebClient.create()
                    .post()
                    .uri(coreBaseUrl + "/api/v1/storage/upload")
                    .header("Authorization", authorization)
                    .body(BodyInserters.fromMultipartData(body))
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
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
            String longLived = WebClient.create(coreBaseUrl).get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/storage/resign")
                            .queryParam("url", url)
                            .queryParam("expireSeconds", 30L * 24 * 3600)
                            .build())
                    .header("Authorization", authorization)
                    .retrieve().bodyToMono(String.class).block();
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
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "上传失败：" + e.getMessage());
        }
    }

    @Operation(summary = "按 objectKey 换取可预览的签名 URL（管理端广告封面编辑预览）")
    @GetMapping("/resign")
    public Result<String> resign(@RequestParam("key") String key,
                                 @RequestHeader("Authorization") String authorization) {
        if (key == null || key.isBlank()) throw new BizException(ErrorCode.BAD_REQUEST, "key 不能为空");
        try {
            String resp = WebClient.create(coreBaseUrl).get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/storage/resign")
                            .queryParam("url", key)
                            .queryParam("expireSeconds", 30L * 24 * 3600)
                            .build())
                    .header("Authorization", authorization)
                    .retrieve().bodyToMono(String.class).block();
            if (resp == null) throw new BizException(ErrorCode.INTERNAL_ERROR, "换签服务无响应");
            JsonNode root = objectMapper.readTree(resp);
            if (root.path("code").asInt() != 200) {
                throw new BizException(ErrorCode.INTERNAL_ERROR, "换签失败：" + root.path("message").asText());
            }
            return Result.ok(root.path("data").asText(null));
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "换签失败：" + e.getMessage());
        }
    }
}
