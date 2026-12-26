package com.edushare.storage.local;

import com.edushare.storage.config.StorageProperties;
import com.edushare.storage.core.ObjectStorage;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * 本地文件系统存储实现（默认后端）。
 * 对象 key 形如 users/2026/08/uuid.jpg，落到 local.path 目录下，防路径穿越。
 */
@Component("localObjectStorage")
public class LocalObjectStorage implements ObjectStorage {

    private final StorageProperties props;

    public LocalObjectStorage(StorageProperties props) {
        this.props = props;
    }

    @Override
    public String backend() { return "local"; }

    private Path resolve(String key) {
        String safe = key == null ? "" : key.replace("\\", "/");
        // 防路径穿越：去掉开头的 / 与 ../
        while (safe.startsWith("/")) safe = safe.substring(1);
        while (safe.startsWith("../")) safe = safe.substring(3);
        Path base = Paths.get(props.getLocalPath()).toAbsolutePath().normalize();
        Path target = base.resolve(safe).normalize();
        if (!target.startsWith(base)) {
            throw new IllegalArgumentException("非法的对象 key");
        }
        return target;
    }

    @Override
    public String put(String key, InputStream data, long contentLength, String contentType) throws Exception {
        Path target = resolve(key);
        Files.createDirectories(target.getParent());
        Files.copy(data, target, StandardCopyOption.REPLACE_EXISTING);
        return url(key);
    }

    @Override
    public byte[] get(String key) throws Exception {
        return Files.readAllBytes(resolve(key));
    }

    @Override
    public void delete(String key) throws Exception {
        Files.deleteIfExists(resolve(key));
    }

    @Override
    public String signedUrl(String key, long expireSeconds) throws Exception {
        // 本地存储无签名概念，返回可访问路径（若配置了 public-base-url 则拼上）
        return url(key);
    }

    @Override
    public boolean exists(String key) throws Exception {
        return Files.exists(resolve(key));
    }

    private String url(String key) {
        String base = props.getLocalPublicBaseUrl();
        if (base == null || base.isBlank()) return "/api/v1/storage/objects/" + key;
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        return base + "/" + key;
    }
}
