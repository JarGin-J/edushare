package com.edushare.storage.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 统一对象存储配置。
 * provider=local 时用本地文件系统（无需密钥，开箱即用）；
 * provider=cos 时用腾讯云 COS（需 secretId/secretKey/bucket/region，全部环境变量注入）。
 */
@Component
public class StorageProperties {

    /** 存储后端：local / cos */
    @Value("${edushare.storage.provider:local}")
    private String provider;

    // ---- 本地存储 ----
    @Value("${edushare.storage.local.path:./data/storage}")
    private String localPath;

    @Value("${edushare.storage.local.public-base-url:}")
    private String localPublicBaseUrl;

    // ---- 腾讯云 COS ----
    @Value("${edushare.storage.cos.secret-id:}")
    private String cosSecretId;
    @Value("${edushare.storage.cos.secret-key:}")
    private String cosSecretKey;
    /** 桶名，形如 mybucket-1250000000 */
    @Value("${edushare.storage.cos.bucket:}")
    private String cosBucket;
    /** 地域，形如 ap-guangzhou */
    @Value("${edushare.storage.cos.region:}")
    private String cosRegion;
    /** 自定义域名/CDN（可选），配置后签名 URL 用该域名 */
    @Value("${edushare.storage.cos.public-base-url:}")
    private String cosPublicBaseUrl;
    /** 自定义访问域名（可选，用于生成外链） */
    @Value("${edushare.storage.cos.endpoint-suffix:}")
    private String endpointSuffix;
    /** 签名 URL 有效期（秒） */
    @Value("${edushare.storage.cos.sign-expire-seconds:3600}")
    private long signExpireSeconds;
    /** 上传最大字节（MB） */
    @Value("${edushare.storage.max-size-mb:50}")
    private long maxSizeMb;

    public boolean isCos() {
        String p = provider == null ? "" : provider.trim().toLowerCase();
        return "cos".equals(p);
    }

    public String getProvider() { return provider; }
    public String getLocalPath() { return localPath; }
    public String getLocalPublicBaseUrl() { return localPublicBaseUrl; }
    public String getCosSecretId() { return cosSecretId; }
    public String getCosSecretKey() { return cosSecretKey; }
    public String getCosBucket() { return cosBucket; }
    public String getCosRegion() { return cosRegion; }
    public String getCosPublicBaseUrl() { return cosPublicBaseUrl; }
    public String getEndpointSuffix() { return endpointSuffix; }
    public long getSignExpireSeconds() { return signExpireSeconds; }
    public long getMaxSizeMb() { return maxSizeMb; }
}
