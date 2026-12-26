package com.edushare.app.controller;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletResponse;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 管理端学信网截图代理：匿名转发到 C 端 /api/v1/public/cert-image。 */
@Tag(name = "认证截图代理", description = "管理端人工审核查看学信网截图")
@RestController
@RequestMapping("/api/v1/admin/cert-image")
public class CertImageProxyController {

    @Value("${edushare.core.base-url:http://server.example.com:8080}")
    private String coreBaseUrl;

    @Operation(summary = "读取学信网截图（匿名只读）")
    @GetMapping
    public void proxy(@RequestParam("url") String url, HttpServletResponse response) throws Exception {
        if (url == null || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            throw new BizException(ErrorCode.BAD_REQUEST, "图片地址无效");
        }
        String target = coreBaseUrl + "/api/v1/public/cert-image?url=" + java.net.URLEncoder.encode(url, "UTF-8");
        HttpURLConnection conn = (HttpURLConnection) new URL(target).openConnection();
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
