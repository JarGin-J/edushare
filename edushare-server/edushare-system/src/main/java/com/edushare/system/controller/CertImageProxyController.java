package com.edushare.system.controller;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.storage.service.StorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletResponse;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 学信网报告截图匿名只读代理：仅用于人工审核页展示。 */
@Tag(name = "认证截图", description = "学信网报告截图只读代理")
@RestController
@RequestMapping("/api/v1/public/cert-image")
public class CertImageProxyController {

    private final StorageService storageService;

    public CertImageProxyController(StorageService storageService) {
        this.storageService = storageService;
    }

    @Operation(summary = "读取学信网报告截图（匿名只读，重签后转发）")
    @GetMapping
    public void proxy(@RequestParam("url") String url, HttpServletResponse response) throws Exception {
        if (url == null || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            throw new BizException(ErrorCode.BAD_REQUEST, "图片地址无效");
        }
        String fresh = url;
        try { fresh = storageService.resignUrl(1L, url, 3600L); } catch (Exception ignored) { }
        HttpURLConnection conn = (HttpURLConnection) new URL(fresh).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(15000);
        response.setContentType("image/jpeg");
        try (InputStream in = conn.getInputStream()) {
            in.transferTo(response.getOutputStream());
        } finally {
            conn.disconnect();
        }
    }
}
